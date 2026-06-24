package crawler.server;

import crawler.model.WorkerInfo;

import java.io.IOException;
import java.net.Socket;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class WorkerRegistry {

    private static final int DEFAULT_HEARTBEAT_TIMEOUT_SECONDS = 30;

    private final ConcurrentHashMap<String, WorkerInfo> workers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Socket> sockets = new ConcurrentHashMap<>();
    private final int heartbeatTimeoutSeconds;

    public WorkerRegistry() {
        this(DEFAULT_HEARTBEAT_TIMEOUT_SECONDS);
    }

    public WorkerRegistry(int heartbeatTimeoutSeconds) {
        this.heartbeatTimeoutSeconds = heartbeatTimeoutSeconds;
    }

    public WorkerInfo register(String workerId) {
        return workers.computeIfAbsent(workerId, WorkerInfo::new);
    }

    public void registerSocket(String workerId, Socket socket) {
        sockets.put(workerId, socket);
    }

    public void recordHeartbeat(String workerId) {
        workers.computeIfAbsent(workerId, WorkerInfo::new).touchHeartbeat();
    }

    public void remove(String workerId) {
        workers.remove(workerId);
        sockets.remove(workerId);
    }

    public WorkerInfo get(String workerId) {
        return workers.get(workerId);
    }

    public Collection<WorkerInfo> getAllWorkers() {
        return workers.values();
    }

    public boolean kick(String workerId) {
        Socket socket = sockets.get(workerId);
        if (socket == null) {
            return false;
        }
        try {
            socket.close();
        } catch (IOException e) {
        }
        return true;
    }

    public List<WorkerInfo> findStaleWorkers() {
        return workers.values().stream()
                .filter(worker -> worker.isStale(heartbeatTimeoutSeconds))
                .toList();
    }

    public int activeWorkerCount() {
        return workers.size();
    }
}
