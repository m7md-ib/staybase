package com.staybase.guest;

import com.staybase.shared.StayBaseProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Encrypts ID and passport numbers, and allergies, with AES-256-GCM. The key is kept outside the database, so a stolen
 * database does not reveal them. Losing the key makes the stored values unreadable.
 */
@Component
public class PersonalDataCipher {

    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKey key;

    public PersonalDataCipher(StayBaseProperties properties) {
        byte[] bytes = keyBytes(properties.idNumbers());
        if (bytes.length != KEY_BYTES) {
            throw new IllegalStateException("STAYBASE_ID_KEY must be 32 random bytes in Base64");
        }
        key = new SecretKeySpec(bytes, "AES");
    }

    /** A new random nonce each time, stored in front of the encrypted text. */
    public byte[] encrypt(String text) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        byte[] encrypted = run(Cipher.ENCRYPT_MODE, nonce, text.getBytes(StandardCharsets.UTF_8));
        byte[] stored = Arrays.copyOf(nonce, NONCE_BYTES + encrypted.length);
        System.arraycopy(encrypted, 0, stored, NONCE_BYTES, encrypted.length);
        return stored;
    }

    public String decrypt(byte[] stored) {
        byte[] nonce = Arrays.copyOf(stored, NONCE_BYTES);
        byte[] encrypted = Arrays.copyOfRange(stored, NONCE_BYTES, stored.length);
        return new String(run(Cipher.DECRYPT_MODE, nonce, encrypted), StandardCharsets.UTF_8);
    }

    private byte[] run(int mode, byte[] nonce, byte[] input) {
        try {
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Personal data could not be processed: wrong key or damaged data", e);
        }
    }

    private byte[] keyBytes(StayBaseProperties.IdNumbers settings) {
        if (settings.key() != null && !settings.key().isBlank()) {
            return Base64.getDecoder().decode(settings.key().strip());
        }
        if (settings.keyFile() == null || settings.keyFile().isBlank()) {
            throw new IllegalStateException("STAYBASE_ID_KEY is missing. See README.md, Settings.");
        }
        return keyFromFile(Path.of(settings.keyFile()));
    }

    /** Development only: creates the key on first start, so nobody has to set one up. */
    private byte[] keyFromFile(Path file) {
        try {
            if (Files.notExists(file)) {
                byte[] created = new byte[KEY_BYTES];
                random.nextBytes(created);
                Files.createDirectories(file.toAbsolutePath().getParent());
                Files.write(file, created);
            }
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
