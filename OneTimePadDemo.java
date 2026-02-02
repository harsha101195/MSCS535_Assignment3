import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

public class OneTimePadDemo {

    public static byte[] otpEncrypt(byte[] plaintext, byte[] key) {
        if (key.length != plaintext.length) {
            throw new IllegalArgumentException("Key must be same length as plaintext.");
        }
        byte[] ciphertext = new byte[plaintext.length];
        for (int i = 0; i < plaintext.length; i++) {
            ciphertext[i] = (byte) (plaintext[i] ^ key[i]);
        }
        return ciphertext;
    }

    public static byte[] otpDecrypt(byte[] ciphertext, byte[] key) {
        return otpEncrypt(ciphertext, key);
    }

    public static void main(String[] args) {
        String message = "MY NAME IS UNKNOWN";

        byte[] plaintext = message.getBytes(StandardCharsets.UTF_8);

        byte[] key = new byte[plaintext.length];
        new SecureRandom().nextBytes(key);

        byte[] ciphertext = otpEncrypt(plaintext, key);
        byte[] decrypted = otpDecrypt(ciphertext, key);

        String keyB64 = Base64.getEncoder().encodeToString(key);
        String ctB64 = Base64.getEncoder().encodeToString(ciphertext);

        System.out.println("Plaintext : " + message);
        System.out.println("Key (b64) : " + keyB64);
        System.out.println("CT  (b64) : " + ctB64);
        System.out.println("Decrypted : " + new String(decrypted, StandardCharsets.UTF_8));
    }
}
