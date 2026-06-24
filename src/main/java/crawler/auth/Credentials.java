package crawler.auth;


public record Credentials(String username, String password) {

    private static final String DELIMITER = ":";

    public static Credentials parse(String raw) {
        String[] parts = raw.split(DELIMITER, 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Невірний формат credentials: очікується 'username:password'");
        }
        return new Credentials(parts[0], parts[1]);
    }

    public String serialize() {
        return username + DELIMITER + password;
    }
}
