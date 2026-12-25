package com.crm.platform.service;
import com.crm.common.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
@Component public final class DeveloperCipher {
 private final byte[] key;
 private final SecureRandom random=new SecureRandom();
 public DeveloperCipher(Environment env){String configured=env.getProperty("CRM_DEVELOPER_ENCRYPTION_KEY",env.getProperty("crm.developer.encryption-key",""));byte[] value=null;if(!configured.isEmpty()){try{value=Base64.getDecoder().decode(configured);}catch(IllegalArgumentException e){throw new IllegalStateException("Developer encryption key must be base64 encoded");}if(value.length!=32)throw new IllegalStateException("Developer encryption key must contain 32 bytes");}else if(Arrays.asList(env.getActiveProfiles()).contains("dev")){try{value=MessageDigest.getInstance("SHA-256").digest((env.getProperty("app.jwt.secret","")+":developer-dev-only").getBytes(StandardCharsets.UTF_8));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}key=value==null?null:value.clone();}
 public boolean configured(){return key!=null;}
 public String encrypt(String company,String name,String plain){if(key==null)throw new ApiException(503,"SECRET_STORAGE_UNAVAILABLE","Configure CRM_DEVELOPER_ENCRYPTION_KEY before saving secrets.");try{byte[] iv=new byte[12];random.nextBytes(iv);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));cipher.updateAAD((company+":"+name).getBytes(StandardCharsets.UTF_8));byte[] encrypted=cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));byte[] payload=new byte[iv.length+encrypted.length];System.arraycopy(iv,0,payload,0,iv.length);System.arraycopy(encrypted,0,payload,iv.length,encrypted.length);return"v1:"+Base64.getEncoder().encodeToString(payload);}catch(GeneralSecurityException e){throw new ApiException(503,"SECRET_STORAGE_UNAVAILABLE","Secret storage could not be completed.");}}
}
