package crawler.protocol;

import crawler.db.Database;
import crawler.db.TaskRepository;
import crawler.model.CrawlResult;
import crawler.model.Task;
import crawler.model.TaskStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TaskRepositoryTest {

    private Database database;
    private TaskRepository repository;

    @BeforeEach
    void setUp() throws SQLException {
        database = Database.inMemory();
        repository = new TaskRepository(database);
    }

    @AfterEach
    void tearDown() throws SQLException {
        database.close();
    }

    @Test
    void save_thenFindById_returnsTheSameTask() throws SQLException {
        Task task = new Task(1, "https://example.com", 5, 0, null);

        repository.save(task);
        Optional<Task> found = repository.findById(1);

        assertTrue(found.isPresent());
        assertEquals("https://example.com", found.get().getUrl());
        assertEquals(5, found.get().getPriority());
    }

    @Test
    void findById_returnsEmptyForUnknownId() throws SQLException {
        Optional<Task> found = repository.findById(999);
        assertTrue(found.isEmpty());
    }

    @Test
    void save_persistsStatusUpdate() throws SQLException {
        Task task = new Task(1, "https://example.com", 1, 0, null);
        repository.save(task);

        task.setStatus(TaskStatus.DONE);
        repository.save(task); // повторний save - має оновити, не дублювати

        Optional<Task> found = repository.findById(1);
        assertEquals(TaskStatus.DONE, found.get().getStatus());
        assertEquals(1, repository.countAll(), "Повторний save не має створювати дублікат рядка");
    }

    @Test
    void findByStatus_returnsOnlyMatchingTasks() throws SQLException {
        Task pending = new Task(1, "https://a.com", 1, 0, null);
        Task done = new Task(2, "https://b.com", 1, 0, null);
        done.setStatus(TaskStatus.DONE);

        repository.save(pending);
        repository.save(done);

        List<Task> doneTasks = repository.findByStatus(TaskStatus.DONE);

        assertEquals(1, doneTasks.size());
        assertEquals("https://b.com", doneTasks.get(0).getUrl());
    }

    @Test
    void findAll_returnsEverySavedTask() throws SQLException {
        repository.save(new Task(1, "https://a.com", 1, 0, null));
        repository.save(new Task(2, "https://b.com", 1, 0, null));
        repository.save(new Task(3, "https://c.com", 1, 0, null));

        List<Task> all = repository.findAll();

        assertEquals(3, all.size());
    }

    @Test
    void save_persistsRetryCount() throws SQLException {
        Task task = new Task(1, "https://example.com", 1, 0, null);
        task.incrementRetryCount();
        task.incrementRetryCount();

        repository.save(task);
        Optional<Task> found = repository.findById(1);

        assertEquals(2, found.get().getRetryCount());
    }
}
