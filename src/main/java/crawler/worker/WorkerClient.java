package crawler.worker;

import crawler.crypto.AesCipher;
import crawler.protocol.Packet;
import crawler.protocol.PacketDecoder;
import crawler.protocol.PacketEncoder;
import crawler.protocol.PacketType;

import java.io.*;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;


public class WorkerClient {

    private final String host;
    private final int port;
    private final String workerId;
    private final AesCipher cipher;
    private final PageScraper scraper = new PageScraper();

    private final PacketEncoder encoder = new PacketEncoder();
    private final PacketDecoder decoder = new PacketDecoder();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    private final BlockingQueue<Packet> responseQueue = new LinkedBlockingQueue<>();
    private final Object writeLock = new Object();

    private Socket socket;
    private DataOutputStream out;
    private volatile boolean running = false;

    public WorkerClient(String host, int port, String workerId, String encryptionKey) {
        this.host = host;
        this.port = port;
        this.workerId = workerId;
        this.cipher = new AesCipher(encryptionKey);
    }

    public void start() throws IOException {
        socket = new Socket(host, port);
        out = new DataOutputStream(socket.getOutputStream());
        DataInputStream in = new DataInputStream(socket.getInputStream());
        running = true;

        Thread readerThread = new Thread(() -> readLoop(in));
        readerThread.setDaemon(true);
        readerThread.start();

        HeartbeatSender heartbeatSender = new HeartbeatSender(out, writeLock, cipher, 10);
        Thread heartbeatThread = new Thread(heartbeatSender);
        heartbeatThread.setDaemon(true);
        heartbeatThread.start();

        authenticate();
        mainLoop();
    }

    private void readLoop(DataInputStream in) {
        try {
            while (running) {
                int length = in.readInt();
                byte[] encrypted = new byte[length];
                in.readFully(encrypted);
                byte[] decrypted = cipher.decrypt(encrypted);
                Packet packet = decoder.decode(new DataInputStream(new ByteArrayInputStream(decrypted)));

                if (packet.type != PacketType.HEARTBEAT) {
                    responseQueue.add(packet);
                }
            }
        } catch (IOException e) {
            running = false;
        }
    }

    private void authenticate() throws IOException {
        send(new Packet(PacketType.AUTH, 0, workerId.getBytes(StandardCharsets.UTF_8)));
        Packet response = awaitResponse();
        System.out.println("Авторизація: " + new String(response.payload, StandardCharsets.UTF_8));
    }

    private void mainLoop() throws IOException {
        while (running) {
            send(new Packet(PacketType.FETCH_TASK, 0, new byte[0]));
            Packet taskPacket = awaitResponse();
            String payload = new String(taskPacket.payload, StandardCharsets.UTF_8);

            if (payload.equals("NO_TASK")) {
                sleepQuietly(3000);
                continue;
            }

            int taskId = taskPacket.taskId;
            String url = payload;
            processTask(taskId, url);
        }
    }

    private static final String RESULT_DELIMITER = "|||";
    private static final String LINKS_DELIMITER = ",";

    private void processTask(int taskId, String url) {
        try {
            String html = fetchPage(url);
            String title = scraper.extractTitle(html);
            List<String> links = scraper.extractLinks(html);

            System.out.println("Задача #" + taskId + " (" + url + "): title=\"" + title
                    + "\", знайдено посилань: " + links.size());

            String resultPayload = title + RESULT_DELIMITER + String.join(LINKS_DELIMITER, links);
            send(new Packet(PacketType.TASK_RESULT, taskId, resultPayload.getBytes(StandardCharsets.UTF_8)));
            awaitResponse();
        } catch (Exception e) {
            System.err.println("Помилка обробки задачі #" + taskId + ": " + e.getMessage());
        }
    }

    private String fetchPage(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }

    private void send(Packet packet) throws IOException {
        byte[] plain = encoder.encode(packet);
        byte[] encrypted = cipher.encrypt(plain);
        synchronized (writeLock) {
            out.writeInt(encrypted.length);
            out.write(encrypted);
            out.flush();
        }
    }

    private Packet awaitResponse() throws IOException {
        try {
            Packet packet = responseQueue.poll(10, java.util.concurrent.TimeUnit.SECONDS);
            if (packet == null) {
                throw new IOException("Сервер не відповів вчасно");
            }
            return packet;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Очікування відповіді перерване", e);
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void stop() throws IOException {
        running = false;
        if (socket != null) {
            socket.close();
        }
    }

    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 9876;
        String workerId = args.length > 2 ? args[2] : "worker-" + System.currentTimeMillis();
        String encryptionKey = args.length > 3 ? args[3] : "meowmeowmeowmeow";

        System.out.println("Запуск робітника " + workerId + ", підключення до " + host + ":" + port);
        WorkerClient worker = new WorkerClient(host, port, workerId, encryptionKey);
        worker.start();
    }
}
