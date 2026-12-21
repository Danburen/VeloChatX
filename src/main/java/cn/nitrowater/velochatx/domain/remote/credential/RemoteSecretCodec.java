package cn.nitrowater.velochatx.domain.remote.credential;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-GCM codec backed by a plugin-local keystore ({@code remote.key} in the data folder).
 * <p>
 * The plaintext API key never touches config or the database: only the ciphertext returned by
 * {@link #encrypt(String)} is persisted. The keystore is created on first use with 32 random
 * bytes and is deliberately not part of the shipped resources or config templates.
 * </p>
 */
public final class RemoteSecretCodec {

    private static final String KEYSTORE_FILE = "remote.key";
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_BYTES = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec key;

    public RemoteSecretCodec(File dataFolder) throws GeneralSecurityException, IOException {
        Path path = new File(dataFolder, KEYSTORE_FILE).toPath();
        byte[] raw;
        if (Files.exists(path)) {
            raw = Base64.getUrlDecoder().decode(
                    Files.readString(path, StandardCharsets.US_ASCII).trim());
        } else {
            raw = new byte[32];
            RANDOM.nextBytes(raw);
            byte[] encoded = Base64.getUrlEncoder().encodeToString(raw)
                    .getBytes(StandardCharsets.US_ASCII);
            Files.write(path, encoded, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        }
        if (raw.length != 32) {
            throw new GeneralSecurityException("Invalid remote keystore length: " + raw.length);
        }
        this.key = new SecretKeySpec(raw, "AES");
    }

    /**
     * Constructor for tests (or degraded startup) with an in-memory keystore byte array.
     */
    public RemoteSecretCodec(byte[] rawKey) throws GeneralSecurityException {
        if (rawKey == null || rawKey.length != 32) {
            throw new GeneralSecurityException("Invalid remote keystore length");
        }
        this.key = new SecretKeySpec(rawKey.clone(), "AES");
    }

    /**
     * @return {@code [12-byte IV][ciphertext + tag]}
     */
    public byte[] encrypt(String plaintext) throws GeneralSecurityException {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        byte[] out = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(encrypted, 0, out, iv.length, encrypted.length);
        return out;
    }

    public String decrypt(byte[] payload) throws GeneralSecurityException {
        if (payload == null || payload.length <= IV_BYTES) {
            throw new GeneralSecurityException("Truncated remote credential");
        }
        byte[] iv = new byte[IV_BYTES];
        System.arraycopy(payload, 0, iv, 0, IV_BYTES);
        byte[] encrypted = new byte[payload.length - IV_BYTES];
        System.arraycopy(payload, IV_BYTES, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }
}
