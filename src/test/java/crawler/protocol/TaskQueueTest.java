package crawler.protocol;

import crawler.model.Task;
import crawler.server.TaskQueue;
import crawler.model.TaskStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TaskQueueTest {

    @Test
    void addTask_rejectsDuplicateUrl() {
        TaskQueue queue = new TaskQueue();

        Task first = queue.addTask("https://example.com", 5, 0, null);
        Task duplicate = queue.addTask("https://example.com", 5, 0, null);

        assertNotNull(first);
        assertNull(duplicate, "Дублікат URL має бути відхилений");
        assertEquals(1, queue.totalCount());
    }

    @Test
    void pollNextTask_returnsHighestPriorityFirst() {
        TaskQueue queue = new TaskQueue();
        queue.addTask("https://low.com", 1, 0, null);
        queue.addTask("https://high.com", 10, 0, null);
        queue.addTask("https://medium.com", 5, 0, null);

        Task first = queue.pollNextTask("worker-1");
        Task second = queue.pollNextTask("worker-1");
        Task third = queue.pollNextTask("worker-1");

        assertEquals("https://high.com", first.getUrl());
        assertEquals("https://medium.com", second.getUrl());
        assertEquals("https://low.com", third.getUrl());
    }

    @Test
    void pollNextTask_sameTaskPriority_breaksTieByCreationOrder() {
        TaskQueue queue = new TaskQueue();
        Task t1 = queue.addTask("https://first.com", 5, 0, null);
        Task t2 = queue.addTask("https://second.com", 5, 0, null);

        Task polled1 = queue.pollNextTask("worker-1");
        Task polled2 = queue.pollNextTask("worker-1");

        assertEquals(t1.getId(), polled1.getId());
        assertEquals(t2.getId(), polled2.getId());
    }

    @Test
    void pollNextTask_setsStatusRunningAndAssignsWorker() {
        TaskQueue queue = new TaskQueue();
        queue.addTask("https://example.com", 1, 0, null);

        Task task = queue.pollNextTask("worker-42");

        assertEquals(TaskStatus.RUNNING, task.getStatus());
        assertEquals("worker-42", task.getAssignedWorkerId());
    }

    @Test
    void pollNextTask_returnsNullWhenQueueEmpty() {
        TaskQueue queue = new TaskQueue();
        assertNull(queue.pollNextTask("worker-1"));
    }

    @Test
    void requeueAfterFailure_returnsTaskToPendingBelowRetryLimit() {
        TaskQueue queue = new TaskQueue();
        Task task = queue.addTask("https://example.com", 1, 0, null);
        queue.pollNextTask("worker-1");

        queue.requeueAfterFailure(task.getId());

        assertEquals(TaskStatus.PENDING, task.getStatus());
        assertEquals(1, task.getRetryCount());
        assertNull(task.getAssignedWorkerId());
        assertEquals(1, queue.pendingCount());
    }

    @Test
    void requeueAfterFailure_marksFailedAfterExceedingRetryLimit() {
        TaskQueue queue = new TaskQueue();
        Task task = queue.addTask("https://example.com", 1, 0, null);

        for (int i = 0; i < 4; i++) {
            queue.pollNextTask("worker-1");
            queue.requeueAfterFailure(task.getId());
        }

        assertEquals(TaskStatus.FAILED, task.getStatus());
        assertEquals(4, task.getRetryCount());
        assertEquals(0, queue.pendingCount(), "Задача FAILED не має лишатись в черзі очікування");
    }

    @Test
    void markDone_setsStatusToDone() {
        TaskQueue queue = new TaskQueue();
        Task task = queue.addTask("https://example.com", 1, 0, null);
        queue.pollNextTask("worker-1");

        queue.markDone(task.getId());

        assertEquals(TaskStatus.DONE, task.getStatus());
    }

    @Test
    void cancelTask_succeedsOnlyWhilePending() {
        TaskQueue queue = new TaskQueue();
        Task runningTask = queue.addTask("https://running.com", 1, 0, null);
        Task pendingTask = queue.addTask("https://pending.com", 1, 0, null);
        queue.pollNextTask("worker-1");

        boolean cancelledPending = queue.cancelTask(pendingTask.getId());

        assertTrue(cancelledPending);
        assertEquals(TaskStatus.CANCELLED, pendingTask.getStatus());
        assertEquals(TaskStatus.RUNNING, runningTask.getStatus());
    }

    @Test
    void cancelTask_failsForRunningTask() {
        TaskQueue queue = new TaskQueue();
        Task task = queue.addTask("https://example.com", 1, 0, null);
        queue.pollNextTask("worker-1");

        boolean cancelled = queue.cancelTask(task.getId());

        assertFalse(cancelled);
        assertEquals(TaskStatus.RUNNING, task.getStatus());
    }

    @Test
    void cancelTask_returnsFalseForUnknownId() {
        TaskQueue queue = new TaskQueue();
        assertFalse(queue.cancelTask(999));
    }
}
