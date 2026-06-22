package crawler.gui;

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


public class UserConnection {

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final AesCipher cipher;
    private final PacketEncoder encoder = new PacketEncoder();
    private final PacketDecoder decoder = new PacketDecoder();

    public UserConnection(String host, int port, String encryptionKey) throws IOException {
        this.socket = new Socket(host, port);
        this.in = new DataInputStream(socket.getInputStream());
        this.out = new DataOutputStream(socket.getOutputStream());
        this.cipher = new AesCipher(encryptionKey);
    }


    public record TaskSubmission(int taskId, String status) {
    }


    public synchronized TaskSubmission addTask(String url) throws IOException {
        send(new Packet(PacketType.NEW_TASK, 0, url.getBytes(StandardCharsets.UTF_8)));
        Packet response = receive();
        String status = new String(response.payload, StandardCharsets.UTF_8);
        return new TaskSubmission(response.taskId, status);
    }


    public synchronized String addToBlacklist(String domain) throws IOException {
        send(new Packet(PacketType.BLACKLIST_ADD, 0, domain.getBytes(StandardCharsets.UTF_8)));
        Packet response = receive();
        return new String(response.payload, StandardCharsets.UTF_8);
    }


    public synchronized String getResult(int taskId) throws IOException {
        send(new Packet(PacketType.GET_RESULT, taskId, new byte[0]));
        Packet response = receive();
        return new String(response.payload, StandardCharsets.UTF_8);
    }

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
