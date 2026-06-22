package crawler.server;

import crawler.crypto.AesCipher;
import crawler.db.Database;
import crawler.db.ResultRepository;
import crawler.db.TaskRepository;
import crawler.model.Task;
import crawler.model.WorkerInfo;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.SQLException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;


public class CrawlerServer {

    private final int port;
    private final TaskQueue taskQueue = new TaskQueue();
    private final WorkerRegistry workerRegistry = new WorkerRegistry();
    private final Blacklist blacklist = new Blacklist();
    private final AesCipher cipher;

    private final Database database;
    private final TaskRepository taskRepository;
    private final ResultRepository resultRepository;

    private final ExecutorService connectionPool = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorServiceWrapper staleWorkerChecker = new ScheduledExecutorServiceWrapper();

    private ServerSocket serverSocket;
    private volatile boolean running = false;

    public CrawlerServer(int port, String encryptionKey, String dbFilePath) throws SQLException {
        this.port = port;
        this.cipher = new AesCipher(encryptionKey);
        this.database = new Database(dbFilePath);
        this.taskRepository = new TaskRepository(database);
        this.resultRepository = new ResultRepository(database);
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        running = true;
        System.out.println("Сервер запущено на порту " + port);

        staleWorkerChecker.scheduleEvery(5, this::reclaimStaleWorkerTasks);

        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, taskQueue, workerRegistry, blacklist,
                        cipher, taskRepository, resultRepository);
                connectionPool.submit(handler);
            } catch (IOException e) {
                if (running) {
                    System.err.println("Помилка прийому з'єднання: " + e.getMessage());
                }
            }
        }
    }

    public void stop() throws IOException {
        running = false;
        staleWorkerChecker.shutdown();
        connectionPool.shutdown();
        if (serverSocket != null) {
            serverSocket.close();
        }
        try {
            database.close();
        } catch (SQLException e) {
            System.err.println("Помилка закриття БД: " + e.getMessage());
        }
    }

    private void reclaimStaleWorkerTasks() {
        for (WorkerInfo worker : workerRegistry.findStaleWorkers()) {
            for (Task task : taskQueue.findRunningTasksByWorker(worker.workerId)) {
                taskQueue.requeueAfterFailure(task.getId());
            }
            workerRegistry.remove(worker.workerId);
            System.out.println("Робітник " + worker.workerId + " відключений через відсутність heartbeat");
        }
    }

    public TaskQueue getTaskQueue() {
        return taskQueue;
    }

    public WorkerRegistry getWorkerRegistry() {
        return workerRegistry;
    }

    public Blacklist getBlacklist() {
        return blacklist;
    }

    public TaskRepository getTaskRepository() {
        return taskRepository;
    }

    public ResultRepository getResultRepository() {
        return resultRepository;
    }


    private static class ScheduledExecutorServiceWrapper {
        private final java.util.concurrent.ScheduledExecutorService executor =
                Executors.newSingleThreadScheduledExecutor();

        void scheduleEvery(int seconds, Runnable task) {
            executor.scheduleAtFixedRate(task, seconds, seconds, TimeUnit.SECONDS);
        }

        void shutdown() {
            executor.shutdown();
        }
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 9876;
        String encryptionKey = args.length > 1 ? args[1] : "meowmeowmeowmeow";
        String dbFilePath = args.length > 2 ? args[2] : "crawler.db";

        CrawlerServer server = new CrawlerServer(port, encryptionKey, dbFilePath);
        server.start();
    }
}
