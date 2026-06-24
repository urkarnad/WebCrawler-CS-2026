package crawler.gui;

import crawler.auth.Role;
import crawler.crypto.AesCipher;
import crawler.protocol.Packet;
import crawler.protocol.PacketDecoder;
import crawler.protocol.PacketEncoder;
import crawler.protocol.PacketType;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;


public class UserConnection implements AutoCloseable {

    private final String host;
    private final int port;
    private final String encryptionKey;
    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final AesCipher cipher;
    private final PacketEncoder encoder = new PacketEncoder();
    private final PacketDecoder decoder = new PacketDecoder();

    private Role currentRole;
    private String currentUsername;

    public UserConnection(String host, int port, String encryptionKey) throws IOException {
        this.host = host;
        this.port = port;
        this.encryptionKey = encryptionKey;
        this.socket = new Socket(host, port);
        this.in = new DataInputStream(socket.getInputStream());
        this.out = new DataOutputStream(socket.getOutputStream());
        this.cipher = new AesCipher(encryptionKey);
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getEncryptionKey() {
        return encryptionKey;
    }

    public record LoginResult(boolean success, Role role, String message) {
    }


    public record TaskSubmission(int taskId, String status) {
    }


    public synchronized LoginResult login(String username, String password) throws IOException {
        send(new Packet(PacketType.AUTH, 0, (username + ":" + password).getBytes(StandardCharsets.UTF_8)));
        Packet response = receive();
        String payload = new String(response.payload, StandardCharsets.UTF_8);

        if (payload.startsWith("ERROR")) {
            return new LoginResult(false, null, payload);
        }

        String[] parts = payload.split("\\|\\|\\|", 2);
        Role role = Role.valueOf(parts[1]);
        this.currentRole = role;
        this.currentUsername = username;
        return new LoginResult(true, role, "Login successful");
    }

    public synchronized String register(String username, String password) throws IOException {
        String payload = username + ":" + password + ":" + Role.USER.name();
        send(new Packet(PacketType.REGISTER, 0, payload.getBytes(StandardCharsets.UTF_8)));
        Packet response = receive();
        return new String(response.payload, StandardCharsets.UTF_8);
    }

    public Role getCurrentRole() {
        return currentRole;
    }

    public String getCurrentUsername() {
        return currentUsername;
    }

    public static final int MAX_DEPTH_CHOICE = 5;

    public synchronized TaskSubmission addTask(String url, int depth, boolean sameDomainOnly) throws IOException {
        String payload = url + "|||" + depth + "|||" + (sameDomainOnly ? "1" : "0");
        send(new Packet(PacketType.NEW_TASK, 0, payload.getBytes(StandardCharsets.UTF_8)));
        Packet response = receive();
        String status = new String(response.payload, StandardCharsets.UTF_8);
        return new TaskSubmission(response.taskId, status);
    }


    public synchronized String addToBlacklist(String domain) throws IOException {
        send(new Packet(PacketType.BLACKLIST_ADD, 0, domain.getBytes(StandardCharsets.UTF_8)));
        Packet response = receive();
        return new String(response.payload, StandardCharsets.UTF_8);
    }

    public record TaskTreeNode(String status, String url) {
    }

    public record TaskTreeResult(boolean found, String errorMessage, String title, java.util.List<TaskTreeNode> tree) {

        public java.util.Map<String, Long> countByStatus() {
            return tree.stream().collect(java.util.stream.Collectors.groupingBy(
                    TaskTreeNode::status, java.util.stream.Collectors.counting()));
        }
    }

    public synchronized TaskTreeResult getResult(int taskId) throws IOException {
        send(new Packet(PacketType.GET_RESULT, taskId, new byte[0]));
        Packet response = receive();
        String payload = new String(response.payload, StandardCharsets.UTF_8);

        if (payload.equals("NOT_FOUND")) {
            return new TaskTreeResult(false, "The result is not yet ready (the task is in processing or not completed).",
                    null, java.util.List.of());
        }
        if (payload.startsWith("ERROR")) {
            return new TaskTreeResult(false, payload, null, java.util.List.of());
        }

        String[] parts = payload.split("\\|\\|\\|", 2);
        String title = parts.length > 0 ? parts[0] : "";
        java.util.List<TaskTreeNode> tree = new java.util.ArrayList<>();
        if (parts.length > 1 && !parts[1].isEmpty()) {
            for (String node : parts[1].split(",")) {
                String[] statusAndUrl = node.split(":", 2);
                if (statusAndUrl.length == 2) {
                    tree.add(new TaskTreeNode(statusAndUrl[0], statusAndUrl[1]));
                }
            }
        }
        return new TaskTreeResult(true, null, title, tree);
    }

    public synchronized String cancelTask(int taskId) throws IOException {
        send(new Packet(PacketType.CANCEL_TASK, taskId, new byte[0]));
        Packet response = receive();
        return new String(response.payload, StandardCharsets.UTF_8);
    }

    public synchronized java.util.List<String> getWorkers() throws IOException {
        send(new Packet(PacketType.GET_WORKERS, 0, new byte[0]));
        Packet response = receive();
        String payload = new String(response.payload, StandardCharsets.UTF_8);
        if (payload.isEmpty()) {
            return java.util.List.of();
        }
        return java.util.Arrays.asList(payload.split(","));
    }


    public synchronized String kickWorker(String workerId) throws IOException {
        send(new Packet(PacketType.KICK_WORKER, 0, workerId.getBytes(StandardCharsets.UTF_8)));
        Packet response = receive();
        return new String(response.payload, StandardCharsets.UTF_8);
    }


    public record Stats(int pending, int running, int done, int failed, int activeWorkers, int blacklistSize) {
    }

    public synchronized Stats getStats() throws IOException {
        send(new Packet(PacketType.GET_STATS, 0, new byte[0]));
        Packet response = receive();
        String payload = new String(response.payload, StandardCharsets.UTF_8);
        String[] parts = payload.split(",");
        return new Stats(
                Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                Integer.parseInt(parts[3]), Integer.parseInt(parts[4]), Integer.parseInt(parts[5])
        );
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    private void send(Packet packet) throws IOException {
        byte[] plain = encoder.encode(packet);
        byte[] encrypted = cipher.encrypt(plain);
        out.writeInt(encrypted.length);
        out.write(encrypted);
        out.flush();
    }

    private Packet receive() throws IOException {
        int length = in.readInt();
        byte[] encrypted = new byte[length];
        in.readFully(encrypted);
        byte[] decrypted = cipher.decrypt(encrypted);
        return decoder.decode(new DataInputStream(new ByteArrayInputStream(decrypted)));
    }
}
