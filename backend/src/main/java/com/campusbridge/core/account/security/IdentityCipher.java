package com.campusbridge.core.account.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class IdentityCipher {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec encryption;
    private final SecretKeySpec index;

    public IdentityCipher(@Value("${campusbridge.identity.secret:${jwt.secret}}") String secret) {
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            encryption = new SecretKeySpec(sha.digest(("identity-cipher:" + secret).getBytes(StandardCharsets.UTF_8)),
                    "AES");
            index = new SecretKeySpec(sha.digest(("identity-index:" + secret).getBytes(StandardCharsets.UTF_8)),
                    "HmacSHA256");
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public String encrypt(String plain) {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        try {
            byte[] cipher = cipher(Cipher.ENCRYPT_MODE, nonce).doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    ByteBuffer.allocate(nonce.length + cipher.length).put(nonce).put(cipher).array());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public String decrypt(String value) {
        var buffer = ByteBuffer.wrap(Base64.getUrlDecoder().decode(value));
        byte[] nonce = new byte[12];
        buffer.get(nonce);
        try {
            byte[] cipher = new byte[buffer.remaining()];
            buffer.get(cipher);
            return new String(cipher(Cipher.DECRYPT_MODE, nonce).doFinal(cipher), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("实名材料解密失败", ex);
        }
    }

    public String index(String number) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(index);
            return HexFormat.of().formatHex(mac.doFinal(number.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private Cipher cipher(int mode, byte[] nonce) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, encryption, new GCMParameterSpec(128, nonce));
        return cipher;
    }
}
