package com.crm.platform.service;

import com.crm.common.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Anonymous budgets shared across instances; only short-lived IP hashes are retained. */
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Spring-managed database collaborator is retained intentionally.")
public class WebformRateLimit {
 private final JdbcTemplate jdbc;
 public WebformRateLimit(JdbcTemplate jdbc){this.jdbc=jdbc;}
 public void check(String token,String remoteAddress,boolean submission){
  long seconds=Instant.now().getEpochSecond(),window=submission?600:60,bucket=seconds/window;
  String key=sha256((submission?"submit":"view")+":"+token+":"+Objects.toString(remoteAddress,"unknown")+":"+bucket);
  jdbc.update("DELETE FROM webform_rate_limits WHERE expires_at<?",Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC)));
  Integer active=jdbc.queryForObject("SELECT COUNT(*) FROM webform_rate_limits",Integer.class);if(active!=null&&active>10000)throw limited();
  try{jdbc.update("INSERT INTO webform_rate_limits(bucket_key,request_count,expires_at) VALUES(?,0,?)",key,Timestamp.valueOf(LocalDateTime.ofEpochSecond((bucket+1)*window,0,ZoneOffset.UTC)));}catch(DuplicateKeyException existing){/* The atomic increment below applies the shared budget. */}
  jdbc.update("UPDATE webform_rate_limits SET request_count=request_count+1 WHERE bucket_key=?",key);
  Integer count=jdbc.queryForObject("SELECT request_count FROM webform_rate_limits WHERE bucket_key=?",Integer.class,key);if(count==null||count>(submission?20:120))throw limited();
 }
 private ApiException limited(){return new ApiException(429,"FORM_RATE_LIMIT","Too many requests. Try again later.");}
 static String sha256(String value){try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder result=new StringBuilder(64);for(byte b:bytes)result.append(String.format(Locale.ROOT,"%02x",b&255));return result.toString();}catch(NoSuchAlgorithmException impossible){throw new IllegalStateException("SHA-256 is required",impossible);}}
}
