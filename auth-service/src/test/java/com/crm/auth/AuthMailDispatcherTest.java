package com.crm.auth;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import com.crm.auth.entity.AuthMailOutbox;
import com.crm.auth.repository.AuthMailOutboxRepository;
import com.crm.auth.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
@ExtendWith(MockitoExtension.class)
class AuthMailDispatcherTest {
    @Mock AuthMailOutboxRepository outbox;
    private final AuthPayloadCipher cipher=new AuthPayloadCipher("test-encryption-key");
    @Mock ResetMailTransport transport;
    @Spy ObjectMapper json=new ObjectMapper();
    @InjectMocks AuthMailDispatcher dispatcher;
    @org.junit.jupiter.api.BeforeEach void injectCipher() {
        org.springframework.test.util.ReflectionTestUtils.setField(dispatcher,"cipher",cipher);
    }
    @Test void sentMeansTransportAcceptedAndTheRecoveryPayloadIsPurged() {
        AuthMailOutbox mail=pending();when(transport.isConfigured()).thenReturn(true);
        when(outbox.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderById(eq("PENDING"),any())).thenReturn(Collections.singletonList(mail));
        dispatcher.dispatch();verify(transport).send("person@example.test","Reset","Single use link");
        assertThat(mail.getStatus()).isEqualTo("SENT");assertThat(mail.getSentAt()).isNotNull();
        assertThat(mail.getEncryptedPayload()).isEqualTo("delivered");
    }
    @Test void transientFailureRemainsRetryableInsteadOfReportingSuccess() {
        AuthMailOutbox mail=pending();when(transport.isConfigured()).thenReturn(true);
        when(outbox.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderById(eq("PENDING"),any())).thenReturn(Collections.singletonList(mail));
        doThrow(new IllegalStateException("secret SMTP detail")).when(transport).send(anyString(),anyString(),anyString());
        dispatcher.dispatch();assertThat(mail.getStatus()).isEqualTo("PENDING");
        assertThat(mail.getAttempts()).isEqualTo(1);assertThat(mail.getSentAt()).isNull();
        assertThat(mail.getErrorMessage()).doesNotContain("secret SMTP detail");
        assertThat(mail.getNextAttemptAt()).isAfter(LocalDateTime.now(ZoneOffset.UTC));
    }
    @Test void expiredLinksAreNotSent() {
        AuthMailOutbox mail=pending();mail.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        when(transport.isConfigured()).thenReturn(true);
        when(outbox.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderById(eq("PENDING"),any())).thenReturn(Collections.singletonList(mail));
        dispatcher.dispatch();assertThat(mail.getStatus()).isEqualTo("FAILED");verify(transport,never()).send(any(),any(),any());
    }
    @Test void disconnectedTransportDoesNotClaimToSendAnything() {
        when(transport.isConfigured()).thenReturn(false);dispatcher.dispatch();verifyNoInteractions(outbox);
    }
    private AuthMailOutbox pending() {
        AuthMailOutbox mail=new AuthMailOutbox();mail.setRecipient("person@example.test");mail.setEncryptedPayload(cipher.encrypt("{\"subject\":\"Reset\",\"body\":\"Single use link\"}"));
        mail.setStatus("PENDING");mail.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(30));return mail;
    }
}
