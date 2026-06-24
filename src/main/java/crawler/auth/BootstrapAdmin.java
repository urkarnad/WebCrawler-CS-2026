package crawler.auth;

import crawler.db.Database;
import crawler.db.UserRepository;

import java.sql.SQLException;

public class BootstrapAdmin {

    public static void main(String[] args) throws SQLException {
        if (args.length < 3) {
            System.err.println("Використання: BootstrapAdmin <dbPath> <username> <password>");
            System.exit(1);
        }
        String dbPath = args[0];
        String username = args[1];
        String password = args[2];

        Database database = new Database(dbPath);
        UserRepository userRepository = new UserRepository(database);

        boolean registered = userRepository.register(username, password, Role.ADMIN);
        if (registered) {
            System.out.println("Створено адміна: " + username);
        } else {
            System.out.println("Користувач " + username + " вже існує,  перевірте роль вручну, якщо потрібно");
        }

        database.close();
    }
}