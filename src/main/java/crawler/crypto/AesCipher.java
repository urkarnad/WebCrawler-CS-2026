package crawler.crypto;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;


public class AesCipher {

    private static final String TRANSFORMATION = "AES/ECB/PKCS5Padding";

    private final SecretKeySpec keySpec;

    public AesCipher(byte[] key) {
        this.keySpec = new SecretKeySpec(key, "AES");
    }

    public AesCipher(String key) {
        this(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public byte[] encrypt(byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec);
            return cipher.doFinal(data);
        } catch (Exception e) {
            throw new RuntimeException("Помилка шифрування: " + e.getMessage(), e);
        }
    }

    public byte[] decrypt(byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec);
            return cipher.doFinal(data);
        } catch (Exception e) {
            throw new RuntimeException("Помилка дешифрування: " + e.getMessage(), e);
        }
    }
}
