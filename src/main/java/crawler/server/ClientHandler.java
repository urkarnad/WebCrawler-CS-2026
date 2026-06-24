package crawler.server;

import crawler.auth.Credentials;
import crawler.auth.JwtUtil;
import crawler.auth.Role;
import crawler.auth.TokenResponse;
import crawler.crypto.AesCipher;
import crawler.db.ResultRepository;
import crawler.db.TaskRepository;
import crawler.db.UserRepository;
import crawler.model.CrawlResult;
import crawler.model.Task;
import crawler.protocol.Packet;
import crawler.protocol.PacketDecoder;
import crawler.protocol.PacketEncoder;
import crawler.protocol.PacketType;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;


public class ClientHandler implements Runnable {

    private static final String RESULT_DELIMITER = "|||";
    private static final String LINKS_DELIMITER = ",";
    private static final int MAX_DEPTH = 5;
    private final Socket socket;
    private final TaskQueue taskQueue;
    private final WorkerRegistry workerRegistry;
    private final Blacklist blacklist;
    private final AesCipher cipher;
    private final TaskRepository taskRepository;
    private final ResultRepository resultRepository;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;

    private final PacketEncoder encoder = new PacketEncoder();
    private final PacketDecoder decoder = new PacketDecoder();

    private JwtUtil.AuthenticatedUser currentUser;
    private String workerId;

    public ClientHandler(Socket socket, TaskQueue taskQueue, WorkerRegistry workerRegistry,
                         Blacklist blacklist, AesCipher cipher,
                         TaskRepository taskRepository, ResultRepository resultRepository,
                         UserRepository userRepository, JwtUtil jwtUtil) {
        this.socket = socket;
        this.taskQueue = taskQueue;
        this.workerRegistry = workerRegistry;
        this.blacklist = blacklist;
        this.cipher = cipher;
        this.taskRepository = taskRepository;
        this.resultRepository = resultRepository;
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
    }

    @Override
    public void run() {
        try (socket;
             DataInputStream rawIn = new DataInputStream(socket.getInputStream());
             DataOutputStream rawOut = new DataOutputStream(socket.getOutputStream())) {

            while (!socket.isClosed()) {
                Packet request = readEncryptedPacket(rawIn);
                Packet response = handlePacket(request);
                if (response != null) {
                    writeEncryptedPacket(rawOut, response);
                }
            }
        } catch (EOFException | java.net.SocketException e) {
        } catch (IOException e) {
            System.err.println("Client processing error: " + e.getMessage());
        } finally {
            if (workerId != null) {
                workerRegistry.remove(workerId);
            }
        }
    }

    private Packet handlePacket(Packet request) {
        return switch (request.type) {
            case AUTH -> handleAuth(request);
            case REGISTER -> handleRegister(request);
            case NEW_TASK -> requireRole(request, Role.USER, this::handleNewTask);
            case FETCH_TASK -> handleFetchTask(request);
            case TASK_RESULT -> handleTaskResult(request);
            case HEARTBEAT -> handleHeartbeat(request);
            case BLACKLIST_ADD -> requireRole(request, Role.ADMIN, this::handleBlacklistAdd);
            case GET_RESULT -> requireAnyAuthenticatedUser(request, this::handleGetResult);
            case KICK_WORKER -> requireRole(request, Role.ADMIN, this::handleKickWorker);
            case GET_STATS -> requireRole(request, Role.ADMIN, this::handleGetStats);
            case GET_WORKERS -> requireRole(request, Role.ADMIN, this::handleGetWorkers);
            case CANCEL_TASK -> requireAnyAuthenticatedUser(request, this::handleCancelTask);
            default -> errorResponse(request.taskId, "Unsupported package type: " + request.type);
        };
    }

    private Packet requireRole(Packet request, Role requiredRole, java.util.function.Function<Packet, Packet> handler) {
        if (currentUser == null) {
            return errorResponse(request.taskId, "Authorization required (AUTH)");
        }
        if (currentUser.role() != requiredRole) {
            return errorResponse(request.taskId,
                    "Insufficient rights: role required " + requiredRole + ", you have " + currentUser.role());
        }
        return handler.apply(request);
    }

    private Packet requireAnyAuthenticatedUser(Packet request, java.util.function.Function<Packet, Packet> handler) {
        if (currentUser == null) {
            return errorResponse(request.taskId, "Authorization required (AUTH)");
        }
        return handler.apply(request);
    }

    private Packet handleAuth(Packet request) {
        String payload = decodeString(request.payload);
        if (payload.contains(":")) {
            return handleUserLogin(request, payload);
        }
        return handleWorkerIdentify(request, payload);
    }

    private Packet handleWorkerIdentify(Packet request, String workerIdValue) {
        this.workerId = workerIdValue;
        workerRegistry.register(workerId);
        workerRegistry.registerSocket(workerId, socket);
        return new Packet(PacketType.AUTH, request.taskId, encodeString("OK"));
    }

    private Packet handleUserLogin(Packet request, String rawCredentials) {
        Credentials credentials;
        try {
            credentials = Credentials.parse(rawCredentials);
        } catch (IllegalArgumentException e) {
            return errorResponse(request.taskId, "Invalid format AUTH: " + e.getMessage());
        }

        try {
            Optional<Role> roleOpt = userRepository.verifyLogin(credentials.username(), credentials.password());
            if (roleOpt.isEmpty()) {
                return errorResponse(request.taskId, "Invalid login or password");
            }

            Role role = roleOpt.get();
            this.currentUser = new JwtUtil.AuthenticatedUser(credentials.username(), role);

            String token = jwtUtil.generateToken(credentials.username(), role);
            TokenResponse tokenResponse = new TokenResponse(token, role);
            String responsePayload = tokenResponse.token() + RESULT_DELIMITER + tokenResponse.role().name();
            return new Packet(PacketType.AUTH, request.taskId, encodeString(responsePayload));
        } catch (SQLException e) {
            return errorResponse(request.taskId, "Login verification error: " + e.getMessage());
        }
    }

    private Packet handleRegister(Packet request) {
        String[] parts = decodeString(request.payload).split(":", 3);
        if (parts.length != 3) {
            return errorResponse(request.taskId, "Invalid REGISTER format: expected 'username:password:role'");
        }

        Role role;
        try {
            role = Role.valueOf(parts[2].toUpperCase());
        } catch (IllegalArgumentException e) {
            return errorResponse(request.taskId, "Unfamiliar role: " + parts[2]);
        }

        try {
            boolean registered = userRepository.register(parts[0], parts[1], role);
            if (!registered) {
                return errorResponse(request.taskId, "A user with this name already exists: " + parts[0]);
            }
            return new Packet(PacketType.REGISTER, request.taskId, encodeString("REGISTERED"));
        } catch (SQLException e) {
            return errorResponse(request.taskId, "Signup error: " + e.getMessage());
        }
    }

    private Packet handleNewTask(Packet request) {
        String payload = decodeString(request.payload);
        String[] parts = payload.split(java.util.regex.Pattern.quote(RESULT_DELIMITER), 3);
        String url = parts[0];
        int requestedDepth = parts.length > 1 ? parseDepthSafely(parts[1]) : 0;
        int depth = Math.max(0, Math.min(requestedDepth, MAX_DEPTH));
        boolean sameDomainOnly = parts.length > 2 && parts[2].equals("1");

        if (!blacklist.isAllowed(url)) {
            return errorResponse(request.taskId, "URL in blacklist: " + url);
        }

        Task task = taskQueue.addTask(url, 1, depth, null, null, currentUser.username(), sameDomainOnly);

        persistTask(task);
        return new Packet(PacketType.NEW_TASK, task.getId(), encodeString("ACCEPTED"));
    }

    private int parseDepthSafely(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private Packet handleFetchTask(Packet request) {
        Task task = taskQueue.pollNextTask(workerId);
        if (task == null) {
            return new Packet(PacketType.FETCH_TASK, 0, encodeString("NO_TASK"));
        }
        persistTask(task);
        String payload = task.getUrl() + RESULT_DELIMITER + task.getDepth();
        return new Packet(PacketType.FETCH_TASK, task.getId(), encodeString(payload));
    }

    private Packet handleTaskResult(Packet request) {
        int taskId = request.taskId;

        Task existingTask = taskQueue.getTaskById(taskId);
        if (existingTask != null && existingTask.getStatus() == crawler.model.TaskStatus.CANCELLED) {
            return new Packet(PacketType.TASK_RESULT, taskId, encodeString("IGNORED_CANCELLED"));
        }

        String payload = decodeString(request.payload);
        String[] parts = payload.split(java.util.regex.Pattern.quote(RESULT_DELIMITER), 3);
        String title = parts.length > 0 ? parts[0] : "";
        int depth = parts.length > 1 ? parseDepthSafely(parts[1]) : 0;
        List<String> links = (parts.length > 2 && !parts[2].isEmpty())
                ? Arrays.asList(parts[2].split(LINKS_DELIMITER))
                : List.of();

        taskQueue.markDone(taskId);

        CrawlResult result = new CrawlResult(taskId, title, null, links);
        persistResult(result);

        Task task = taskQueue.getTaskById(taskId);
        if (task != null) {
            persistTask(task);
        }

        if (depth > 0) {
            enqueueDiscoveredLinks(links, depth - 1, taskId);
        }

        return new Packet(PacketType.TASK_RESULT, taskId, encodeString("STORED"));
    }

    private void enqueueDiscoveredLinks(List<String> links, int childDepth, int parentTaskId) {
        Task parentTask = taskQueue.getTaskById(parentTaskId);
        String ownerUsername = parentTask != null ? parentTask.getOwnerUsername() : null;
        Integer rootTaskId = parentTask != null ? parentTask.getRootTaskId() : null;
        boolean sameDomainOnly = parentTask != null && parentTask.isSameDomainOnly();

        String rootDomain = null;
        if (sameDomainOnly && rootTaskId != null) {
            Task rootTask = taskQueue.getTaskById(rootTaskId);
            rootDomain = rootTask != null ? extractDomain(rootTask.getUrl()) : null;
        }

        for (String link : links) {
            if (link.isBlank() || !blacklist.isAllowed(link)) {
                continue;
            }
            if (sameDomainOnly && rootDomain != null && !rootDomain.equalsIgnoreCase(extractDomain(link))) {
                continue;
            }
            Task newTask = taskQueue.addTask(link, 1, childDepth, parentTaskId, rootTaskId, ownerUsername, sameDomainOnly);
            if (newTask != null) {
                persistTask(newTask);
            }
        }
    }

    private String extractDomain(String url) {
        try {
            String host = java.net.URI.create(url).getHost();
            return host;
        } catch (Exception e) {
            return null;
        }
    }

    private Packet handleHeartbeat(Packet request) {
        if (workerId != null) {
            workerRegistry.recordHeartbeat(workerId);
        }
        return new Packet(PacketType.HEARTBEAT, request.taskId, new byte[0]);
    }

    private Packet handleBlacklistAdd(Packet request) {
        String domain = decodeString(request.payload);
        blacklist.addDomain(domain);
        return new Packet(PacketType.BLACKLIST_ADD, request.taskId, encodeString("ADDED"));
    }


    private Packet handleKickWorker(Packet request) {
        String targetWorkerId = decodeString(request.payload);
        boolean kicked = workerRegistry.kick(targetWorkerId);
        String responseText = kicked ? "KICKED" : "NOT_FOUND";
        return new Packet(PacketType.KICK_WORKER, request.taskId, encodeString(responseText));
    }

    private Packet handleGetWorkers(Packet request) {
        String workerIds = workerRegistry.getAllWorkers().stream()
                .map(crawler.model.WorkerInfo::getWorkerId)
                .collect(java.util.stream.Collectors.joining(LINKS_DELIMITER));
        return new Packet(PacketType.GET_WORKERS, request.taskId, encodeString(workerIds));
    }

    private Packet handleGetStats(Packet request) {
        try {
            List<Task> allTasks = taskRepository.findAll();
            long pending = allTasks.stream().filter(t -> t.getStatus() == crawler.model.TaskStatus.PENDING).count();
            long running = allTasks.stream().filter(t -> t.getStatus() == crawler.model.TaskStatus.RUNNING).count();
            long done = allTasks.stream().filter(t -> t.getStatus() == crawler.model.TaskStatus.DONE).count();
            long failed = allTasks.stream().filter(t -> t.getStatus() == crawler.model.TaskStatus.FAILED).count();
            int workers = workerRegistry.activeWorkerCount();
            int blacklistSize = blacklist.getBlockedDomains().size();

            String stats = String.join(LINKS_DELIMITER,
                    String.valueOf(pending), String.valueOf(running), String.valueOf(done),
                    String.valueOf(failed), String.valueOf(workers), String.valueOf(blacklistSize));
            return new Packet(PacketType.GET_STATS, request.taskId, encodeString(stats));
        } catch (SQLException e) {
            return errorResponse(request.taskId, "Error reading statistics from the database: " + e.getMessage());
        }
    }

    private Packet handleGetResult(Packet request) {
        int taskId = request.taskId;
        try {
            var resultOpt = resultRepository.findByTaskId(taskId);
            if (resultOpt.isEmpty()) {
                return new Packet(PacketType.GET_RESULT, taskId, encodeString("NOT_FOUND"));
            }
            CrawlResult result = resultOpt.get();

            List<Task> subtree = taskQueue.collectSubtree(taskId);
            String treePayload = subtree.stream()
                    .map(t -> t.getStatus().name() + ":" + t.getUrl())
                    .collect(java.util.stream.Collectors.joining(LINKS_DELIMITER));

            String payload = result.title + RESULT_DELIMITER + treePayload;
            return new Packet(PacketType.GET_RESULT, taskId, encodeString(payload));
        } catch (SQLException e) {
            return errorResponse(taskId, "Error reading statistics from the database: " + e.getMessage());
        }
    }

    private Packet handleCancelTask(Packet request) {
        int taskId = request.taskId;
        Task rootTask = taskQueue.getTaskById(taskId);
        if (rootTask == null) {
            return errorResponse(taskId, "Task not found: #" + taskId);
        }

        boolean isOwner = rootTask.getOwnerUsername() != null
                && rootTask.getOwnerUsername().equals(currentUser.username());
        boolean isAdmin = currentUser.role() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            return errorResponse(taskId, "Insufficient rights: only the task owner or an admin can cancel it");
        }

        int cancelledCount = taskQueue.cancelSubtree(taskId);
        if (cancelledCount == 0) {
            return errorResponse(taskId,
                    "Task cannot be cancelled (status: " + rootTask.getStatus() + ", no pending/running descendants)");
        }

        for (Task task : taskQueue.collectSubtree(taskId)) {
            persistTask(task);
        }
        return new Packet(PacketType.CANCEL_TASK, taskId, encodeString("CANCELLED"));
    }

    private Packet errorResponse(int taskId, String message) {
        return new Packet(PacketType.BROADCAST, taskId, encodeString("ERROR: " + message));
    }

    private void persistTask(Task task) {
        try {
            taskRepository.save(task);
        } catch (SQLException e) {
            System.err.println("Unable to save task #" + task.getId() + " in DB: " + e.getMessage());
        }
    }

    private void persistResult(CrawlResult result) {
        try {
            resultRepository.save(result);
        } catch (SQLException e) {
            System.err.println("Unable to save task result #" + result.taskId + " in DB: " + e.getMessage());
        }
    }

    private Packet readEncryptedPacket(DataInputStream rawIn) throws IOException {
        int encryptedLength = rawIn.readInt();
        byte[] encrypted = new byte[encryptedLength];
        rawIn.readFully(encrypted);
        byte[] decrypted = cipher.decrypt(encrypted);

        DataInputStream decodedStream = new DataInputStream(new ByteArrayInputStream(decrypted));
        return decoder.decode(decodedStream);
    }

    private void writeEncryptedPacket(DataOutputStream rawOut, Packet packet) throws IOException {
        byte[] plain = encoder.encode(packet);
        byte[] encrypted = cipher.encrypt(plain);
        rawOut.writeInt(encrypted.length);
        rawOut.write(encrypted);
        rawOut.flush();
    }

    private String decodeString(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private byte[] encodeString(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
