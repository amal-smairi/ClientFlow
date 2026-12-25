package com.crm.auth.service;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
@Component
public final class AuthPayloadCipher {
    private final byte[] key;
    private final SecureRandom random=new SecureRandom();
    public AuthPayloadCipher(@Value("${app.jwt.secret}") String secret) {
        try { key=MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)); }
        catch(GeneralSecurityException ex) { throw new IllegalStateException("Encryption unavailable",ex); }
    }
    public String encrypt(String plaintext) {
        byte[] nonce=new byte[12];random.nextBytes(nonce);
        try {
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));
            byte[] ciphertext=cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(nonce)+"."+Base64.getEncoder().encodeToString(ciphertext);
        } catch(GeneralSecurityException ex) { throw new IllegalStateException("Unable to protect recovery email",ex); }
    }
    public String decrypt(String encoded) {
        String[] parts=encoded.split("\\.",-1);
        if(parts.length!=2)throw new IllegalArgumentException("Invalid encrypted email");
        try {
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,Base64.getDecoder().decode(parts[0])));
            return new String(cipher.doFinal(Base64.getDecoder().decode(parts[1])),StandardCharsets.UTF_8);
        } catch(GeneralSecurityException ex) { throw new IllegalStateException("Unable to read recovery email",ex); }
    }
}
