package com.crm.integration;
import com.crm.integration.service.*;
import com.crm.integration.entity.EmailMessage;
import com.crm.integration.repository.EmailMessageRepository;
import com.crm.integration.client.QueuedAuthorizationClient;
import com.crm.common.security.SystemDelegation;
import org.junit.jupiter.api.*;
import java.util.*;
import java.time.*;
import java.util.concurrent.Callable;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class EmailMessageRunnerTest {
 private EmailMessageRepository repository;private EmailService email;private QueuedAuthorizationClient auth;private EmailMessageRunner runner;private EmailMessage message;
 @BeforeEach void setup()throws Exception{repository=mock(EmailMessageRepository.class);email=mock(EmailService.class);auth=mock(QueuedAuthorizationClient.class);EmailMessageService messages=mock(EmailMessageService.class);when(messages.list(any())).thenReturn(Collections.emptyList());SystemDelegation delegation=mock(SystemDelegation.class);when(delegation.call(anyString(),any())).thenAnswer(i->((Callable<?>)i.getArgument(1)).call());runner=new EmailMessageRunner(repository,messages,email,delegation,auth);message=new EmailMessage();message.setId(31L);message.setCompanyId("a");message.setOwnerUserId(7L);message.setTo("sri@example.invalid");message.setSubject("Followup");message.setBody("Thank you");message.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));when(repository.locked(31L)).thenReturn(Optional.of(message));when(auth.check(anyMap())).thenReturn(Collections.singletonMap("authorized",true));}
 @Test void revokedSenderStopsBeforeTransport(){when(auth.check(anyMap())).thenReturn(Collections.singletonMap("authorized",false));runner.execute(31);assertEquals("CANCELLED",message.getStatus());verifyNoInteractions(email);}
 @Test void authorizationUnavailableRetriesWithoutSending(){when(auth.check(anyMap())).thenThrow(new IllegalStateException("offline"));runner.execute(31);assertEquals("QUEUED",message.getStatus());assertTrue(message.getAvailableAt().isAfter(LocalDateTime.now(ZoneOffset.UTC)));verifyNoInteractions(email);}
 @Test void sandboxHistoryAndRetriesUseStableDeliveryKey(){when(email.sendSimpleEmail(any())).thenAnswer(i->{assertEquals("message:31",((com.crm.integration.dto.EmailRequest)i.getArgument(0)).getIdempotencyKey());return Collections.singletonMap("status","SANDBOX_VALIDATED");});runner.execute(31);runner.execute(31);assertEquals("SANDBOX_VALIDATED",message.getStatus());verify(email,times(1)).sendSimpleEmail(any());}
 @Test void unknownOrSuppressedOutcomesNeverResend(){when(email.sendSimpleEmail(any())).thenReturn(Collections.singletonMap("status","UNKNOWN"));runner.execute(31);runner.execute(31);assertEquals("UNKNOWN",message.getStatus());verify(email,times(1)).sendSimpleEmail(any());}
 @Test void futureAndCancelledMessagesAreNeverClaimed(){message.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(1));runner.execute(31);message.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));message.setStatus("CANCELLED");runner.execute(31);verifyNoInteractions(auth,email);}
}
