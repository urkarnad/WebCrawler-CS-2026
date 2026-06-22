package crawler.db;

import crawler.model.CrawlResult;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;


public class ResultRepository {

    private static final String LINKS_DELIMITER = "|";

    private final Connection connection;


    public ResultRepository(Database database) {

        this.connection = database.getConnection();
    }


    public void save(CrawlResult result) throws SQLException {
        String sql = """
                INSERT INTO results (task_id, title, raw_content, found_links)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(task_id) DO UPDATE SET
                    title = excluded.title,
                    raw_content = excluded.raw_content,
                    found_links = excluded.found_links
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, result.taskId);
            statement.setString(2, result.title);
            statement.setString(3, result.rawContent);
            statement.setString(4, String.join(LINKS_DELIMITER, result.foundLinks));
            statement.executeUpdate();
        }
    }


    public Optional<CrawlResult> findByTaskId(int taskId) throws SQLException {
        String sql = "SELECT * FROM results WHERE task_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, taskId);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }


    public List<CrawlResult> searchByKeyword(String keyword) throws SQLException {
        List<CrawlResult> results = new ArrayList<>();
        String sql = "SELECT * FROM results WHERE title LIKE ? OR raw_content LIKE ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            String pattern = "%" + keyword + "%";
            statement.setString(1, pattern);
            statement.setString(2, pattern);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }


    private CrawlResult mapRow(ResultSet rs) throws SQLException {
        String linksRaw = rs.getString("found_links");
        List<String> links = (linksRaw == null || linksRaw.isEmpty())
                ? List.of()
                : List.of(linksRaw.split("\\" + LINKS_DELIMITER));

        return new CrawlResult(
                rs.getInt("task_id"),
                rs.getString("title"),
                rs.getString("raw_content"),
                links
        );
    }
}
