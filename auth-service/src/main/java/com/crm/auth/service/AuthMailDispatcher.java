package com.crm.auth.service;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.crm.auth.entity.AuthMailOutbox;
import com.crm.auth.repository.AuthMailOutboxRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
@Component @ConditionalOnProperty(name="app.mail.dispatch-enabled",havingValue="true")
public class AuthMailDispatcher {
    @Autowired private AuthMailOutboxRepository outbox;
    @Autowired private AuthPayloadCipher cipher;
    @Autowired private ObjectMapper json;
    @Autowired private ResetMailTransport transport;
    @Scheduled(fixedDelayString="${app.mail.poll-ms:5000}") @Transactional
    public void dispatch() {
        if(!transport.isConfigured())return;
        LocalDateTime now=LocalDateTime.now(ZoneOffset.UTC);
        for(AuthMailOutbox mail:outbox.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderById("PENDING",now)) {
            if(!"PENDING".equals(mail.getStatus()))continue;
            if(!mail.getExpiresAt().isAfter(now)) {
                mail.setStatus("FAILED");mail.setErrorMessage("Recovery link expired before delivery");
                mail.setEncryptedPayload("expired");continue;
            }
            try {
                Map<String,String> payload=json.readValue(cipher.decrypt(mail.getEncryptedPayload()),new TypeReference<Map<String,String>>(){});
                transport.send(mail.getRecipient(),payload.get("subject"),payload.get("body"));
                mail.setStatus("SENT");mail.setSentAt(now);mail.setErrorMessage(null);
                // Purge the encrypted link as soon as transport accepts delivery.
                mail.setEncryptedPayload("delivered");
            } catch(com.fasterxml.jackson.core.JsonProcessingException | RuntimeException ex) {
                mail.setAttempts(mail.getAttempts()+1);
                mail.setErrorMessage("Mail delivery failed. Check the configured transport.");
                if(mail.getAttempts()>=5)mail.setStatus("FAILED");
                else mail.setNextAttemptAt(now.plusMinutes(1L << mail.getAttempts()));
            }
        }
    }
}
