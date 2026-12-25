package com.crm.integration;
import com.crm.common.security.*;
import com.crm.integration.dto.EmailRequest;
import com.crm.integration.entity.*;
import com.crm.integration.repository.DeliveryRepository;
import com.crm.integration.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class EmailDeliveryTest {
    private ActorContext.Scope scope;private JavaMailSender sender;private EmailService service;private IntegrationConnection connection;private DeliveryRepository repository;private EmailSuppressionService suppressions;
    @BeforeEach void setup(){scope=ActorContext.with(new Actor(7,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"test"));sender=mock(JavaMailSender.class);ConnectionService connections=mock(ConnectionService.class);connection=new IntegrationConnection();connection.setCompanyId("company-a");connection.setEnabled(true);connection.setMode("SANDBOX");when(connections.deliveryConnection("SMTP")).thenReturn(connection);when(connections.getSmtpFrom()).thenReturn("crm@example.invalid");repository=mock(DeliveryRepository.class);Map<String,DeliveryReceipt> receipts=new HashMap<>();when(repository.findByCompanyIdAndIdempotencyKey(anyString(),anyString())).thenAnswer(i->Optional.ofNullable(receipts.get(i.getArgument(0)+":"+i.getArgument(1))));when(repository.saveAndFlush(any())).thenAnswer(i->{DeliveryReceipt receipt=i.getArgument(0);if(receipt.getId()==null)receipt.setId((long)receipts.size()+1);receipts.put(receipt.getCompanyId()+":"+receipt.getIdempotencyKey(),receipt);return receipt;});suppressions=mock(EmailSuppressionService.class);service=new EmailService(sender,connections,new DeliveryStore(repository),new ObjectMapper(),suppressions);}
    @AfterEach void close(){scope.close();}
    private EmailRequest request(){EmailRequest request=new EmailRequest();request.setTo("customer@example.invalid");request.setSubject("Hello");request.setBody("Message");request.setIdempotencyKey("event-123");return request;}
    @Test void sandboxPersistsEvidenceWithoutSending(){Map<String,Object> result=service.sendSimpleEmail(request());assertEquals("SANDBOX_VALIDATED",result.get("status"));assertNotNull(result.get("deliveryId"));verifyNoInteractions(sender);}
    @Test void repeatedRequestReturnsOriginalReceipt(){Map<String,Object> first=service.sendSimpleEmail(request());Map<String,Object> second=service.sendSimpleEmail(request());assertEquals(first.get("deliveryId"),second.get("deliveryId"));verify(repository,times(2)).saveAndFlush(any());verifyNoInteractions(sender);}
    @Test void changedPayloadCannotReuseIdempotencyKey(){service.sendSimpleEmail(request());EmailRequest changed=request();changed.setBody("Different message");assertEquals(409,assertThrows(ResponseStatusException.class,()->service.sendSimpleEmail(changed)).getStatus().value());}
    @Test void liveTransportUncertaintyDoesNotTriggerAutomaticDuplicate(){connection.setMode("LIVE");doThrow(new MailSendException("Timeout")).when(sender).send(any(org.springframework.mail.SimpleMailMessage.class));assertEquals("UNKNOWN",service.sendSimpleEmail(request()).get("status"));assertEquals("UNKNOWN",service.sendSimpleEmail(request()).get("status"));verify(sender,times(1)).send(any(org.springframework.mail.SimpleMailMessage.class));}
    @Test void invalidRecipientNeverCreatesReceipt(){EmailRequest request=request();request.setTo("bad-address");assertThrows(IllegalArgumentException.class,()->service.sendSimpleEmail(request));verifyNoInteractions(repository);}
    @Test void optedOutAddressProducesSkippedReceiptWithoutAnyTransport(){when(suppressions.blocked(anyString(),anyCollection())).thenReturn(true);assertEquals("SKIPPED",service.sendSimpleEmail(request()).get("status"));assertEquals("SKIPPED",service.sendSimpleEmail(request()).get("status"));verifyNoInteractions(sender);}

}
