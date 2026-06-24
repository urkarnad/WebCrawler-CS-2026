package crawler.protocol;


import crawler.auth.Credentials;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CredentialsTest {

    @Test
    void parse_splitsUsernameAndPassword() {
        Credentials credentials = Credentials.parse("darya:secret123");

        assertEquals("darya", credentials.username());
        assertEquals("secret123", credentials.password());
    }

    @Test
    void parse_handlesPasswordContainingColon() {
        Credentials credentials = Credentials.parse("darya:pass:with:colons");

        assertEquals("darya", credentials.username());
        assertEquals("pass:with:colons", credentials.password());
    }

    @Test
    void parse_throwsOnMissingDelimiter() {
        assertThrows(IllegalArgumentException.class, () -> Credentials.parse("no-colon-here"));
    }

    @Test
    void serialize_roundTripsCorrectly() {
        Credentials original = new Credentials("darya", "secret123");
        Credentials parsed = Credentials.parse(original.serialize());

        assertEquals(original, parsed);
    }
}
