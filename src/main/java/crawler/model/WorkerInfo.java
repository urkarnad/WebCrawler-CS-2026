package crawler.model;

import java.time.Instant;

public class WorkerInfo {

    public final String workerId;
    public volatile Instant lastHeartbeat;
    public volatile boolean busy;

    public WorkerInfo(String workerId) {
        this.workerId = workerId;
        this.lastHeartbeat = Instant.now();
        this.busy = false;
    }

    public String getWorkerId() {
        return workerId;
    }

    public Instant getLastHeartbeat() {
        return lastHeartbeat;
    }

    public void touchHeartbeat() {
        this.lastHeartbeat = Instant.now();
    }

    public boolean isBusy() {
        return busy;
    }

    public void setBusy(boolean busy) {
        this.busy = busy;
    }

    public boolean isStale(int timeoutSeconds) {
        return Instant.now().isAfter(lastHeartbeat.plusSeconds(timeoutSeconds));
    }
}
