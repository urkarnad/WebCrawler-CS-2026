package crawler.db;


import crawler.model.Task;
import crawler.model.TaskStatus;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;


public class TaskRepository {

    private final Connection connection;

    public TaskRepository(Database database) {
        this.connection = database.getConnection();
    }

    public void save(Task task) throws SQLException {
        String sql = """
                INSERT INTO tasks (id, url, priority, depth, status, retry_count, created_at, owner_username, root_task_id, same_domain_only)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    status = excluded.status,
                    retry_count = excluded.retry_count
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, task.getId());
            statement.setString(2, task.getUrl());
            statement.setInt(3, task.getPriority());
            statement.setInt(4, task.getDepth());
            statement.setString(5, task.getStatus().name());
            statement.setInt(6, task.getRetryCount());
            statement.setString(7, task.getCreatedAt().toString());
            statement.setString(8, task.getOwnerUsername());
            statement.setInt(9, task.getRootTaskId());
            statement.setInt(10, task.isSameDomainOnly() ? 1 : 0);
            statement.executeUpdate();
        }
    }


    public Optional<Task> findById(int id) throws SQLException {
        String sql = "SELECT * FROM tasks WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }


    public List<Task> findAll() throws SQLException {
        List<Task> tasks = new ArrayList<>();
        String sql = "SELECT * FROM tasks ORDER BY id";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                tasks.add(mapRow(rs));
            }
        }
        return tasks;
    }


    public List<Task> findByStatus(TaskStatus status) throws SQLException {
        List<Task> tasks = new ArrayList<>();
        String sql = "SELECT * FROM tasks WHERE status = ? ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    tasks.add(mapRow(rs));
                }
            }
        }
        return tasks;
    }


    public int countAll() throws SQLException {
        String sql = "SELECT COUNT(*) FROM tasks";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }


    private Task mapRow(ResultSet rs) throws SQLException {
        Task task = new Task(
                rs.getInt("id"),
                rs.getString("url"),
                rs.getInt("priority"),
                rs.getInt("depth"),
                null,
                rs.getInt("root_task_id"),
                rs.getString("owner_username"),
                rs.getInt("same_domain_only") != 0
        );
        task.setStatus(TaskStatus.valueOf(rs.getString("status")));
        for (int i = 0; i < rs.getInt("retry_count"); i++) {
            task.incrementRetryCount();
        }
        return task;
    }
}
