package crawler.protocol;

import crawler.model.WorkerInfo;
import crawler.server.WorkerRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorkerRegistryTest {

    @Test
    void register_addsNewWorker() {
        WorkerRegistry registry = new WorkerRegistry();

        WorkerInfo worker = registry.register("worker-1");

        assertNotNull(worker);
        assertEquals("worker-1", worker.workerId);
        assertEquals(1, registry.activeWorkerCount());
    }

    @Test
    void register_returnsSameInstanceForSameWorkerId() {
        WorkerRegistry registry = new WorkerRegistry();

        WorkerInfo first = registry.register("worker-1");
        WorkerInfo second = registry.register("worker-1");

        assertSame(first, second);
        assertEquals(1, registry.activeWorkerCount());
    }

    @Test
    void recordHeartbeat_registersUnknownWorkerAutomatically() {
        WorkerRegistry registry = new WorkerRegistry();

        registry.recordHeartbeat("worker-unknown");

        assertNotNull(registry.get("worker-unknown"));
    }

    @Test
    void remove_deletesWorkerFromRegistry() {
        WorkerRegistry registry = new WorkerRegistry();
        registry.register("worker-1");

        registry.remove("worker-1");

        assertNull(registry.get("worker-1"));
        assertEquals(0, registry.activeWorkerCount());
    }

    @Test
    void findStaleWorkers_detectsWorkerPastTimeout() throws InterruptedException {
        WorkerRegistry registry = new WorkerRegistry(0);
        registry.register("worker-1");

        Thread.sleep(50);

        List<WorkerInfo> stale = registry.findStaleWorkers();

        assertEquals(1, stale.size());
        assertEquals("worker-1", stale.get(0).workerId);
    }

    @Test
    void findStaleWorkers_doesNotFlagFreshWorker() {
        WorkerRegistry registry = new WorkerRegistry(30);
        registry.register("worker-1");

        List<WorkerInfo> stale = registry.findStaleWorkers();

        assertTrue(stale.isEmpty());
    }

    @Test
    void recordHeartbeat_refreshesStaleWorkerBackToFresh() throws InterruptedException {
        WorkerRegistry registry = new WorkerRegistry(1);
        registry.register("worker-1");

        Thread.sleep(1100);
        assertEquals(1, registry.findStaleWorkers().size(), "Worker мав стати stale після паузи довшої за timeout");

        registry.recordHeartbeat("worker-1");

        assertTrue(registry.findStaleWorkers().isEmpty(), "Worker мав знову стати 'живим' після recordHeartbeat");
    }
}

