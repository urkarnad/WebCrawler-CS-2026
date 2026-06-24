package crawler.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;


public class Database {

    private final Connection connection;

    public Database(String dbFilePath) throws SQLException {
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + dbFilePath);
        createTables();
    }


    public static Database inMemory() throws SQLException {
        return new Database(":memory:");
    }

    private void createTables() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS tasks (
                        id INTEGER PRIMARY KEY,
                        url TEXT NOT NULL,
                        priority INTEGER NOT NULL,
                        depth INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        retry_count INTEGER NOT NULL DEFAULT 0,
                        created_at TEXT NOT NULL
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS results (
                        task_id INTEGER PRIMARY KEY,
                        title TEXT,
                        raw_content TEXT,
                        found_links TEXT,
                        FOREIGN KEY (task_id) REFERENCES tasks(id)
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        username TEXT PRIMARY KEY,
                        password_hash TEXT NOT NULL,
                        role TEXT NOT NULL
                    )
                    """);
        }
    }

    public Connection getConnection() {
        return connection;
    }

    public void close() throws SQLException {
        connection.close();
    }
}
