package crawler.server;

import crawler.crypto.AesCipher;
import crawler.db.ResultRepository;
import crawler.db.TaskRepository;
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


public class ClientHandler implements Runnable {

    private static final String RESULT_DELIMITER = "|||";
    private static final String LINKS_DELIMITER = ",";

    private final Socket socket;
    private final TaskQueue taskQueue;
    private final WorkerRegistry workerRegistry;
    private final Blacklist blacklist;
    private final AesCipher cipher;
    private final TaskRepository taskRepository;
    private final ResultRepository resultRepository;

    private final PacketEncoder encoder = new PacketEncoder();
    private final PacketDecoder decoder = new PacketDecoder();

    private String workerId;

    public ClientHandler(Socket socket, TaskQueue taskQueue, WorkerRegistry workerRegistry,
                         Blacklist blacklist, AesCipher cipher,
                         TaskRepository taskRepository, ResultRepository resultRepository) {
        this.socket = socket;
        this.taskQueue = taskQueue;
        this.workerRegistry = workerRegistry;
        this.blacklist = blacklist;
        this.cipher = cipher;
        this.taskRepository = taskRepository;
        this.resultRepository = resultRepository;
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
            System.err.println("Помилка обробки клієнта: " + e.getMessage());
        } finally {
            if (workerId != null) {
                workerRegistry.remove(workerId);
            }
        }
    }

    private Packet handlePacket(Packet request) {
        return switch (request.type) {
            case AUTH -> handleAuth(request);
            case NEW_TASK -> handleNewTask(request);
            case FETCH_TASK -> handleFetchTask(request);
            case TASK_RESULT -> handleTaskResult(request);
            case HEARTBEAT -> handleHeartbeat(request);
            case BLACKLIST_ADD -> handleBlacklistAdd(request);
            case GET_RESULT -> handleGetResult(request);
            default -> errorResponse(request.taskId, "Непідтримуваний тип пакету: " + request.type);
        };
    }

    private Packet handleAuth(Packet request) {
        this.workerId = decodeString(request.payload);
        workerRegistry.register(workerId);
        return new Packet(PacketType.AUTH, request.taskId, encodeString("OK"));
    }

    private Packet handleNewTask(Packet request) {
        String url = decodeString(request.payload);

        if (!blacklist.isAllowed(url)) {
            return errorResponse(request.taskId, "URL у чорному списку: " + url);
        }

        Task task = taskQueue.addTask(url, 1, 0, null);
        if (task == null) {
            return errorResponse(request.taskId, "URL вже додано раніше: " + url);
        }

        persistTask(task);
        return new Packet(PacketType.NEW_TASK, task.getId(), encodeString("ACCEPTED"));
    }

    private Packet handleFetchTask(Packet request) {
        Task task = taskQueue.pollNextTask(workerId);
        if (task == null) {
            return new Packet(PacketType.FETCH_TASK, 0, encodeString("NO_TASK"));
        }
        persistTask(task);
        return new Packet(PacketType.FETCH_TASK, task.getId(), encodeString(task.getUrl()));
    }

    private Packet handleTaskResult(Packet request) {
        String payload = decodeString(request.payload);
        String[] parts = payload.split(java.util.regex.Pattern.quote(RESULT_DELIMITER), 2);
        String title = parts.length > 0 ? parts[0] : "";
        List<String> links = (parts.length > 1 && !parts[1].isEmpty())
                ? Arrays.asList(parts[1].split(LINKS_DELIMITER))
                : List.of();

        int taskId = request.taskId;
        taskQueue.markDone(taskId);

        CrawlResult result = new CrawlResult(taskId, title, null, links);
        persistResult(result);

        Task task = taskQueue.getTaskById(taskId);
        if (task != null) {
            persistTask(task);
        }

        return new Packet(PacketType.TASK_RESULT, taskId, encodeString("STORED"));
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


    private Packet handleGetResult(Packet request) {
        int taskId = request.taskId;
        try {
            var resultOpt = resultRepository.findByTaskId(taskId);
            if (resultOpt.isEmpty()) {
                return new Packet(PacketType.GET_RESULT, taskId, encodeString("NOT_FOUND"));
            }
            CrawlResult result = resultOpt.get();
            String payload = result.title + RESULT_DELIMITER
                    + String.join(LINKS_DELIMITER, result.foundLinks);
            return new Packet(PacketType.GET_RESULT, taskId, encodeString(payload));
        } catch (SQLException e) {
            return errorResponse(taskId, "Помилка читання результату з БД: " + e.getMessage());
        }
    }

    private Packet errorResponse(int taskId, String message) {
        return new Packet(PacketType.BROADCAST, taskId, encodeString("ERROR: " + message));
    }

    private void persistTask(Task task) {
        try {
            taskRepository.save(task);
        } catch (SQLException e) {
            System.err.println("Не вдалося зберегти задачу #" + task.getId() + " в БД: " + e.getMessage());
        }
    }

    private void persistResult(CrawlResult result) {
        try {
            resultRepository.save(result);
        } catch (SQLException e) {
            System.err.println("Не вдалося зберегти результат задачі #" + result.taskId + " в БД: " + e.getMessage());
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
