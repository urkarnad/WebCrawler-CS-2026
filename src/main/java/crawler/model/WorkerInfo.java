package crawler.model;

import java.time.Instant;

public class WorkerInfo {
    public String workerId;
    volatile Instant lastHeartbeat;
    volatile boolean busy;

    public WorkerInfo(String workerId) {
        this.workerId = workerId;
        this.lastHeartbeat = Instant.now();
        this.busy = false;
    }

    public void touchHeartbeat() {
        this.lastHeartbeat = Instant.now();
    }

    public boolean isBusy() {
        return busy;
    }

    public boolean isStale(int timeoutSeconds) {
        return Instant.now().isAfter(lastHeartbeat.plusSeconds(timeoutSeconds));
    }
}
