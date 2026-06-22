package crawler.worker;

import crawler.crypto.AesCipher;
import crawler.protocol.Packet;
import crawler.protocol.PacketEncoder;
import crawler.protocol.PacketType;

import java.io.DataOutputStream;
import java.io.IOException;


public class HeartbeatSender implements Runnable {

    private final DataOutputStream out;
    private final Object writeLock;
    private final AesCipher cipher;
    private final int intervalSeconds;
    private final PacketEncoder encoder = new PacketEncoder();

    private volatile boolean running = true;

    public HeartbeatSender(DataOutputStream out, Object writeLock, AesCipher cipher, int intervalSeconds) {
        this.out = out;
        this.writeLock = writeLock;
        this.cipher = cipher;
        this.intervalSeconds = intervalSeconds;
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(intervalSeconds * 1000L);
                sendHeartbeat();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (IOException e) {
                running = false;
            }
        }
    }

    private void sendHeartbeat() throws IOException {
        Packet heartbeat = new Packet(PacketType.HEARTBEAT, 0, new byte[0]);
        byte[] plain = encoder.encode(heartbeat);
        byte[] encrypted = cipher.encrypt(plain);

        synchronized (writeLock) {
            out.writeInt(encrypted.length);
            out.write(encrypted);
            out.flush();
        }
    }

    public void stop() {
        running = false;
    }
}
