package crawler.server;

import crawler.crypto.AesCipher;
import crawler.model.Task;
import crawler.protocol.Packet;
import crawler.protocol.PacketDecoder;
import crawler.protocol.PacketEncoder;
import crawler.protocol.PacketType;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;


public class ClientHandler implements Runnable {

    private final Socket socket;
    private final TaskQueue taskQueue;
    private final WorkerRegistry workerRegistry;
    private final Blacklist blacklist;
    private final AesCipher cipher;

    private final PacketEncoder encoder = new PacketEncoder();
    private final PacketDecoder decoder = new PacketDecoder();

    private String workerId;

    public ClientHandler(Socket socket, TaskQueue taskQueue, WorkerRegistry workerRegistry,
                         Blacklist blacklist, AesCipher cipher) {
        this.socket = socket;
        this.taskQueue = taskQueue;
        this.workerRegistry = workerRegistry;
        this.blacklist = blacklist;
        this.cipher = cipher;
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
        return new Packet(PacketType.NEW_TASK, task.getId(), encodeString("ACCEPTED"));
    }

    private Packet handleFetchTask(Packet request) {
        Task task = taskQueue.pollNextTask(workerId);
        if (task == null) {
            return new Packet(PacketType.FETCH_TASK, 0, encodeString("NO_TASK"));
        }
        return new Packet(PacketType.FETCH_TASK, task.getId(), encodeString(task.getUrl()));
    }

    private Packet handleTaskResult(Packet request) {
        taskQueue.markDone(request.taskId);
        return new Packet(PacketType.TASK_RESULT, request.taskId, encodeString("STORED"));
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

    private Packet errorResponse(int taskId, String message) {
        return new Packet(PacketType.BROADCAST, taskId, encodeString("ERROR: " + message));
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
