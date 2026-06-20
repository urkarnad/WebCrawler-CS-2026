package crawler.protocol;

import crawler.crypto.AesCipher;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class AesCipherTest {

    private static final String KEY = "meowmeowmeowmeow";

    @Test
    void encryptThenDecrypt_isReversible() {
        AesCipher cipher = new AesCipher(KEY);
        byte[] original = "Hello, distributed crawler!".getBytes(StandardCharsets.UTF_8);

        byte[] encrypted = cipher.encrypt(original);
        byte[] decrypted = cipher.decrypt(encrypted);

        assertArrayEquals(original, decrypted);
    }

    @Test
    void encrypt_producesDifferentBytesThanOriginal() {
        AesCipher cipher = new AesCipher(KEY);
        byte[] original = "some plain text data".getBytes(StandardCharsets.UTF_8);

        byte[] encrypted = cipher.encrypt(original);

        assertFalse(java.util.Arrays.equals(original, encrypted));
    }

    @Test
    void encrypt_handlesEmptyData() {
        AesCipher cipher = new AesCipher(KEY);

        byte[] encrypted = cipher.encrypt(new byte[0]);
        byte[] decrypted = cipher.decrypt(encrypted);

        assertEquals(0, decrypted.length);
    }

    @Test
    void encrypt_handlesDataLongerThanOneBlock() {
        AesCipher cipher = new AesCipher(KEY);
        byte[] original = "This is a much longer message that spans multiple AES blocks for sure"
                .getBytes(StandardCharsets.UTF_8);

        byte[] decrypted = cipher.decrypt(cipher.encrypt(original));

        assertArrayEquals(original, decrypted);
    }

    @Test
    void decrypt_failsWithWrongKey() {
        AesCipher correctCipher = new AesCipher(KEY);
        AesCipher wrongCipher = new AesCipher("differentkey1234");

        byte[] encrypted = correctCipher.encrypt("secret data".getBytes(StandardCharsets.UTF_8));

        assertThrows(RuntimeException.class, () -> wrongCipher.decrypt(encrypted));
    }

    @Test
    void constructor_rejectsInvalidKeyLength() {
        AesCipher cipher = new AesCipher("short");

        assertThrows(RuntimeException.class, () -> cipher.encrypt("data".getBytes(StandardCharsets.UTF_8)));
    }
}