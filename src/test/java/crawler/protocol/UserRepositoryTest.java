package crawler.protocol;


import crawler.auth.Role;
import crawler.db.Database;
import crawler.db.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class UserRepositoryTest {

    private Database database;
    private UserRepository repository;

    @BeforeEach
    void setUp() throws SQLException {
        database = Database.inMemory();
        repository = new UserRepository(database);
    }

    @AfterEach
    void tearDown() throws SQLException {
        database.close();
    }

    @Test
    void register_succeedsForNewUsername() throws SQLException {
        boolean result = repository.register("darya", "password123", Role.USER);
        assertTrue(result);
    }

    @Test
    void register_failsForDuplicateUsername() throws SQLException {
        repository.register("darya", "password123", Role.USER);
        boolean secondAttempt = repository.register("darya", "differentpassword", Role.ADMIN);

        assertFalse(secondAttempt);
    }

    @Test
    void verifyLogin_succeedsWithCorrectCredentials() throws SQLException {
        repository.register("darya", "password123", Role.ADMIN);

        Optional<Role> result = repository.verifyLogin("darya", "password123");

        assertTrue(result.isPresent());
        assertEquals(Role.ADMIN, result.get());
    }

    @Test
    void verifyLogin_failsWithWrongPassword() throws SQLException {
        repository.register("darya", "password123", Role.USER);

        Optional<Role> result = repository.verifyLogin("darya", "wrongpassword");

        assertTrue(result.isEmpty());
    }

    @Test
    void verifyLogin_failsForUnknownUsername() throws SQLException {
        Optional<Role> result = repository.verifyLogin("ghost", "anypassword");
        assertTrue(result.isEmpty());
    }

//    @Test
//    void findByUsername_returnsRoleForExistingUser() throws SQLException {
//        repository.register("worker1", "pass", Role.WORKER);
//
//        Optional<Role> result = repository.findByUsername("worker1");
//
//        assertTrue(result.isPresent());
//        assertEquals(Role.WORKER, result.get());
//    }

    @Test
    void findByUsername_returnsEmptyForUnknownUser() throws SQLException {
        assertTrue(repository.findByUsername("nobody").isEmpty());
    }

    @Test
    void register_doesNotStorePasswordInPlainText() throws SQLException {
        repository.register("darya", "supersecret", Role.USER);

        try (var statement = database.getConnection().prepareStatement(
                "SELECT password_hash FROM users WHERE username = ?")) {
            statement.setString(1, "darya");
            try (var rs = statement.executeQuery()) {
                assertTrue(rs.next());
                assertNotEquals("supersecret", rs.getString("password_hash"));
            }
        }
    }
}
