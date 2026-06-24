package crawler.protocol;


import crawler.auth.PasswordHasher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hash_isDeterministic() {
        assertEquals(hasher.hash("mypassword"), hasher.hash("mypassword"));
    }

    @Test
    void hash_differentPasswordsProduceDifferentHashes() {
        assertNotEquals(hasher.hash("password1"), hasher.hash("password2"));
    }

    @Test
    void hash_doesNotReturnThePlainPassword() {
        String hash = hasher.hash("secret");
        assertNotEquals("secret", hash);
    }

    @Test
    void matches_returnsTrueForCorrectPassword() {
        String hash = hasher.hash("correct-password");
        assertTrue(hasher.matches("correct-password", hash));
    }

    @Test
    void matches_returnsFalseForWrongPassword() {
        String hash = hasher.hash("correct-password");
        assertFalse(hasher.matches("wrong-password", hash));
    }
}
