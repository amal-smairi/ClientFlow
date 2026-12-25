package com.crm.integration.service;
import com.crm.integration.entity.DeliveryReceipt;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
public final class DeliverySupport {
    private DeliverySupport() { }
    public static String key(String requested) { String key=requested==null||requested.trim().isEmpty()?UUID.randomUUID().toString():requested;
        if(!key.matches("[A-Za-z0-9_.:/-]{1,190}"))throw new IllegalArgumentException("Invalid idempotency key");return key; }
    public static String hash(ObjectMapper mapper,Object value) {
        try {byte[] digest=MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsString(value).getBytes(StandardCharsets.UTF_8));StringBuilder text=new StringBuilder();for(byte item:digest)text.append(String.format("%02x",item&255));return text.toString();}
        catch(com.fasterxml.jackson.core.JsonProcessingException|java.security.NoSuchAlgorithmException ex){throw new IllegalArgumentException("Delivery request must be serializable");}
    }
    public static Map<String,Object> result(DeliveryReceipt receipt) {Map<String,Object> result=new LinkedHashMap<>();result.put("status",receipt.getStatus());result.put("deliveryId",receipt.getId());result.put("idempotencyKey",receipt.getIdempotencyKey());result.put("httpStatus",receipt.getHttpStatus());result.put("error",receipt.getErrorMessage());result.put("retryable",false);return result;}
}
