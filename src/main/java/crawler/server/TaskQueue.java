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

    private final Set<String> knownUrls = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<Integer, Task> tasksById = new ConcurrentHashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);

    private static final int MAX_RETRY_COUNT = 3;

    public synchronized Task addTask(String url, int priority, int depth, Integer parentTaskId) {
        if (!knownUrls.add(url)) {
            return null;
        }
        int id = idGenerator.getAndIncrement();
        Task task = new Task(id, url, priority, depth, parentTaskId);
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
        return task;
    }

    public synchronized void markDone(int taskId) {
        Task task = tasksById.get(taskId);
        if (task != null) {
            task.setStatus(TaskStatus.DONE);
        }
    }

    public synchronized void requeueAfterFailure(int taskId) {
        Task task = tasksById.get(taskId);
        if (task == null) {
            return;
        }
        task.incrementRetryCount();
        task.setAssignedWorkerId(null);

        if (task.getRetryCount() > MAX_RETRY_COUNT) {
            task.setStatus(TaskStatus.FAILED);
        } else {
            task.setStatus(TaskStatus.PENDING);
            queue.add(task);
        }
    }

    public synchronized boolean cancelTask(int taskId) {
        Task task = tasksById.get(taskId);
        if (task == null || task.getStatus() != TaskStatus.PENDING) {
            return false;
        }
        task.setStatus(TaskStatus.CANCELLED);
        queue.remove(task);
        return true;
    }

    public Task getTaskById(int taskId) {
        return tasksById.get(taskId);
    }

    public synchronized java.util.List<Task> findRunningTasksByWorker(String workerId) {
        return tasksById.values().stream()
                .filter(task -> task.getStatus() == TaskStatus.RUNNING
                        && workerId.equals(task.getAssignedWorkerId()))
                .toList();
    }

    public synchronized int pendingCount() {
        return queue.size();
    }

    public int totalCount() {
        return tasksById.size();
    }
}
