package crawler.server;

import crawler.model.Task;
import crawler.model.TaskStatus;

import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class TaskQueue {
    private final PriorityQueue<Task> queue = new PriorityQueue<>(
            (a, b) -> {
                int byPriority = Integer.compare(b.getPriority(), a.getPriority());
                if (byPriority != 0) return byPriority;
                return Integer.compare(a.getId(), b.getId());
            }
    );

    private final ConcurrentHashMap<Integer, Task> tasksById = new ConcurrentHashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);

    private final ConcurrentHashMap<Integer, Set<String>> urlsByRoot = new ConcurrentHashMap<>();

    private static final int MAX_RETRY_COUNT = 3;

    public synchronized Task addTask(String url, int priority, int depth, Integer parentTaskId,
                                     Integer rootTaskId, String ownerUsername, boolean sameDomainOnly) {
        int id = idGenerator.getAndIncrement();
        int actualRootTaskId = (rootTaskId != null) ? rootTaskId : id;

        Set<String> seenUrls = urlsByRoot.computeIfAbsent(actualRootTaskId, k -> ConcurrentHashMap.newKeySet());
        if (!seenUrls.add(url)) {
            return null;
        }

        Task task = new Task(id, url, priority, depth, parentTaskId, actualRootTaskId, ownerUsername, sameDomainOnly);
        tasksById.put(id, task);
        queue.add(task);
        return task;
    }

    public synchronized Task pollNextTask(String workerId) {
        Task task = queue.poll();
        if (task == null) {
            return null;
        }
        task.setStatus(TaskStatus.RUNNING);
        task.setAssignedWorkerId(workerId);
        task.setRunningSince(java.time.Instant.now());
        return task;
    }

    public synchronized void markDone(int taskId) {
        Task task = tasksById.get(taskId);
        if (task != null) {
            task.setStatus(TaskStatus.DONE);
            task.setRunningSince(null);
        }
    }

    public synchronized void requeueAfterFailure(int taskId) {
        Task task = tasksById.get(taskId);
        if (task == null) {
            return;
        }
        task.incrementRetryCount();
        task.setAssignedWorkerId(null);
        task.setRunningSince(null);

        if (task.getRetryCount() > MAX_RETRY_COUNT) {
            task.setStatus(TaskStatus.FAILED);
        } else {
            task.setStatus(TaskStatus.PENDING);
            queue.add(task);
        }
    }

    public synchronized boolean cancelTask(int taskId) {
        Task task = tasksById.get(taskId);
        if (task == null) {
            return false;
        }
        TaskStatus status = task.getStatus();
        if (status != TaskStatus.PENDING && status != TaskStatus.RUNNING) {
            return false;
        }
        if (status == TaskStatus.PENDING) {
            queue.remove(task);
        }
        task.setStatus(TaskStatus.CANCELLED);
        task.setRunningSince(null);
        return true;
    }

    public synchronized int cancelSubtree(int rootTaskId) {
        java.util.List<Task> subtree = collectSubtree(rootTaskId);
        int cancelledCount = 0;
        for (Task task : subtree) {
            if (cancelTask(task.getId())) {
                cancelledCount++;
            }
        }
        return cancelledCount;
    }

    public Task getTaskById(int taskId) {
        return tasksById.get(taskId);
    }

    public synchronized java.util.List<Task> collectSubtree(int rootTaskId) {
        Task root = tasksById.get(rootTaskId);
        if (root == null) {
            return java.util.List.of();
        }

        java.util.List<Task> result = new java.util.ArrayList<>();
        java.util.Deque<Integer> toVisit = new java.util.ArrayDeque<>();
        toVisit.add(rootTaskId);

        while (!toVisit.isEmpty()) {
            int currentId = toVisit.poll();
            Task current = tasksById.get(currentId);
            if (current == null) {
                continue;
            }
            result.add(current);

            for (Task candidate : tasksById.values()) {
                if (candidate.getParentTaskId() != null && candidate.getParentTaskId() == currentId) {
                    toVisit.add(candidate.getId());
                }
            }
        }
        return result;
    }

    public synchronized java.util.List<Task> findRunningTasksByWorker(String workerId) {
        return tasksById.values().stream()
                .filter(task -> task.getStatus() == TaskStatus.RUNNING
                        && workerId.equals(task.getAssignedWorkerId()))
                .toList();
    }

    public synchronized java.util.List<Task> findStaleRunningTasks(int timeoutSeconds) {
        java.time.Instant cutoff = java.time.Instant.now().minusSeconds(timeoutSeconds);
        return tasksById.values().stream()
                .filter(task -> task.getStatus() == TaskStatus.RUNNING
                        && task.getRunningSince() != null
                        && task.getRunningSince().isBefore(cutoff))
                .toList();
    }

    public synchronized int pendingCount() {
        return queue.size();
    }

    public int totalCount() {
        return tasksById.size();
    }
}
