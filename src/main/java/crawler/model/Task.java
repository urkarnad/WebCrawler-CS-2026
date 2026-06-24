package crawler.model;

import java.time.Instant;

public class Task {
    private final int id;
    private final String url;
    private final int priority;
    private final int depth;
    private final Integer parentTaskId;
    private final int rootTaskId;
    private final String ownerUsername;
    private final boolean sameDomainOnly;

    private volatile TaskStatus status;
    private volatile int retryCount;
    private volatile String assignedWorkerId;
    private volatile Instant runningSince;
    private final Instant createdAt;

    public Task(int id, String url, int priority, int depth, Integer parentTaskId, int rootTaskId,
                String ownerUsername, boolean sameDomainOnly) {
        this.id = id;
        this.url = url;
        this.priority = priority;
        this.depth = depth;
        this.parentTaskId = parentTaskId;
        this.rootTaskId = rootTaskId;
        this.ownerUsername = ownerUsername;
        this.sameDomainOnly = sameDomainOnly;
        this.status = TaskStatus.PENDING;
        this.retryCount = 0;
        this.assignedWorkerId = null;
        this.createdAt = Instant.now();
    }

    public int getId() {
        return id;
    }

    public String getUrl() {
        return url;
    }

    public int getPriority() {
        return priority;
    }

    public int getDepth() {
        return depth;
    }

    public Integer getParentTaskId() {
        return parentTaskId;
    }

    public int getRootTaskId() {
        return rootTaskId;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public boolean isSameDomainOnly() {
        return sameDomainOnly;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void incrementRetryCount() {
        this.retryCount++;
    }

    public String getAssignedWorkerId() {
        return assignedWorkerId;
    }

    public void setAssignedWorkerId(String assignedWorkerId) {
        this.assignedWorkerId = assignedWorkerId;
    }

    public Instant getRunningSince() {
        return runningSince;
    }

    public void setRunningSince(Instant runningSince) {
        this.runningSince = runningSince;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return "Task{id=" + id + ", url='" + url + "', priority=" + priority
                + ", depth=" + depth + ", status=" + status + ", retryCount=" + retryCount + "}";
    }
}
