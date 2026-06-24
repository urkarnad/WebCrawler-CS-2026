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
import java.time.Duration;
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

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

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
        System.out.println("Authorization: " + new String(response.payload, StandardCharsets.UTF_8));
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
            if (payload.startsWith("ERROR")) {
                System.err.println("FETCH_TASK rejected: " + payload);
                sleepQuietly(3000);
                continue;
            }

            int taskId = taskPacket.taskId;
            String[] parts = payload.split(java.util.regex.Pattern.quote(RESULT_DELIMITER), 2);
            String url = parts[0];
            int depth = parts.length > 1 ? parseIntSafely(parts[1]) : 0;
            processTask(taskId, url, depth);
        }
    }

    private static final String RESULT_DELIMITER = "|||";
    private static final String LINKS_DELIMITER = ",";

    private void processTask(int taskId, String url, int depth) {
        try {
            String html = fetchPage(url);
            String title = scraper.extractTitle(html);
            List<String> links = scraper.extractLinks(html, url);

            System.out.println("Task #" + taskId + " (" + url + ", depth=" + depth + "): title=\"" + title
                    + "\", links found: " + links.size());

            String resultPayload = title + RESULT_DELIMITER + depth + RESULT_DELIMITER
                    + String.join(LINKS_DELIMITER, links);
            send(new Packet(PacketType.TASK_RESULT, taskId, resultPayload.getBytes(StandardCharsets.UTF_8)));
            awaitResponse();
        } catch (Exception e) {
            System.err.println("Task processing error #" + taskId + ": " + e.getMessage());
        }
    }

    private int parseIntSafely(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String fetchPage(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "Mozilla/5.0 (compatible; DistributedCrawlerBot/1.0; university project)")
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() >= 400) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        }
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
                throw new IOException("The server did not respond in time.");
            }
            return packet;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Waiting for response interrupted", e);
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

    public static void main(String[] args) throws IOException, InterruptedException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 9876;
        String workerIdPrefix = args.length > 2 ? args[2] : "worker-" + System.currentTimeMillis();
        String encryptionKey = args.length > 3 ? args[3] : "meowmeowmeowmeow";
        int workerCount = args.length > 4 ? Integer.parseInt(args[4]) : 1;

        System.out.println("Starting " + workerCount + " worker(s), connecting to " + host + ":" + port);

        List<Thread> workerThreads = new java.util.ArrayList<>();
        for (int i = 1; i <= workerCount; i++) {
            String workerId = (workerCount == 1) ? workerIdPrefix : workerIdPrefix + "-" + i;
            Thread workerThread = new Thread(() -> {
                try {
                    WorkerClient worker = new WorkerClient(host, port, workerId, encryptionKey);
                    System.out.println("Worker starting " + workerId);
                    worker.start();
                } catch (IOException e) {
                    System.err.println("Worker " + workerId + " failed to start: " + e.getMessage());
                }
            }, "worker-thread-" + workerId);
            workerThread.start();
            workerThreads.add(workerThread);
        }

        for (Thread workerThread : workerThreads) {
            workerThread.join();
        }
    }
}
