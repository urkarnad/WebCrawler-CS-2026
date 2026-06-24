package crawler.db;

import crawler.auth.PasswordHasher;
import crawler.auth.Role;

import java.sql.*;
import java.util.Optional;


public class UserRepository {

    private final Connection connection;
    private final PasswordHasher hasher = new PasswordHasher();

    public UserRepository(Database database) {
        this.connection = database.getConnection();
    }


    public boolean register(String username, String plainPassword, Role role) throws SQLException {
        if (findByUsername(username).isPresent()) {
            return false;
        }
        String sql = "INSERT INTO users (username, password_hash, role) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, hasher.hash(plainPassword));
            statement.setString(3, role.name());
            statement.executeUpdate();
        }
        return true;
    }


    public Optional<Role> verifyLogin(String username, String plainPassword) throws SQLException {
        String sql = "SELECT password_hash, role FROM users WHERE username = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                String storedHash = rs.getString("password_hash");
                if (!hasher.matches(plainPassword, storedHash)) {
                    return Optional.empty();
                }
                return Optional.of(Role.valueOf(rs.getString("role")));
            }
        }
    }

    public Optional<Role> findByUsername(String username) throws SQLException {
        String sql = "SELECT role FROM users WHERE username = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(Role.valueOf(rs.getString("role")));
                }
                return Optional.empty();
            }
        }
    }
}
