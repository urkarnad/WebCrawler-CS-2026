package crawler.auth;

import crawler.db.Database;
import crawler.db.UserRepository;

import java.sql.SQLException;

/**
 * Допоміжна утиліта командного рядка: створює користувача з роллю ADMIN
 * напряму через UserRepository, без мережі.
 *
 * Потрібна, бо реєстрація через GUI (RegisterWindow) завжди створює роль
 * USER - це свідоме рішення, щоб ніхто не міг сам собі призначити ADMIN
 * через звичайну форму реєстрації. Першого адміна треба створити якось
 * інакше, і це найпростіший спосіб - без потреби вручну редагувати SQLite.
 *
 * Подальших адмінів (якщо знадобляться) можна або створювати тим самим
 * способом, або - якщо буде потреба - додати в AdminPanel кнопку
 * "підвищити юзера до ADMIN", яка покличе UserRepository так само,
 * тільки через мережу від імені вже залогіненого адміна.
 */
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
            System.out.println("Користувач " + username + " вже існує - перевірте роль вручну, якщо потрібно");
        }

        database.close();
    }
}