package com.crm.integration.service;
import com.crm.common.security.ActorContext;
import com.crm.integration.dto.EmailRequest;
import com.crm.integration.entity.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.*;
import org.springframework.stereotype.Service;
import javax.mail.internet.MimeMessage;
import java.util.*;
@Service
public class EmailService {
    private final JavaMailSender sender;private final ConnectionService connections;private final DeliveryStore store;private final ObjectMapper mapper;private final EmailSuppressionService suppressions;
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The SMTP sender, connection, receipt and suppression services are intentionally shared Spring-managed dependencies.")
    public EmailService(JavaMailSender sender,ConnectionService connections,DeliveryStore store,ObjectMapper mapper,EmailSuppressionService suppressions){this.sender=sender;this.connections=connections;this.store=store;this.mapper=mapper.copy();this.suppressions=suppressions;}
    public Map<String,Object> sendSimpleEmail(EmailRequest request){return send(request,false);}
    public Map<String,Object> sendHtmlEmail(EmailRequest request){return send(request,true);}
    private Map<String,Object> send(EmailRequest request,boolean html) {
        String company=ActorContext.current().getCompanyId();validateRequest(request);List<String> recipients=concat(request.getCc(),request.getBcc());recipients.add(request.getTo());boolean suppressed=suppressions.blocked(company,recipients);
        IntegrationConnection connection=suppressed?null:connections.deliveryConnection("SMTP");
        Map<String,Object> payload=new LinkedHashMap<>();payload.put("to",request.getTo());payload.put("subject",request.getSubject());payload.put("body",request.getBody());payload.put("html",html);payload.put("cc",request.getCc());payload.put("bcc",request.getBcc());payload.put("mode",suppressed?"SUPPRESSED":connection.getMode());
        String key=DeliverySupport.key(request.getIdempotencyKey()), hash=DeliverySupport.hash(mapper,payload);
        DeliveryStore.Claim claim;
        try {claim=store.open(company,"SMTP",key,hash,request.getTo());}
        catch(DataIntegrityViolationException ex){return DeliverySupport.result(store.sameRequest(store.find(company,key).orElseThrow(()->ex),hash));}
        if(!claim.isCreated())return DeliverySupport.result(claim.getReceipt());
        DeliveryReceipt receipt=claim.getReceipt();
        if(suppressed)return DeliverySupport.result(store.complete(receipt,"SKIPPED","Recipient opted out; no transport send was attempted",null));
        if("SANDBOX".equals(connection.getMode())) {receipt=store.complete(receipt,"SANDBOX_VALIDATED",null,null);connectionState(connection,true);return DeliverySupport.result(receipt);}
        try {
            if(html){MimeMessage message=sender.createMimeMessage();MimeMessageHelper helper=new MimeMessageHelper(message,false,"UTF-8");helper.setFrom(connections.getSmtpFrom());helper.setTo(request.getTo());helper.setSubject(request.getSubject());helper.setText(request.getBody(),true);helper.setCc(request.getCc().toArray(new String[0]));helper.setBcc(request.getBcc().toArray(new String[0]));sender.send(message);}
            else {SimpleMailMessage message=new SimpleMailMessage();message.setFrom(connections.getSmtpFrom());message.setTo(request.getTo());message.setSubject(request.getSubject());message.setText(request.getBody());message.setCc(request.getCc().toArray(new String[0]));message.setBcc(request.getBcc().toArray(new String[0]));sender.send(message);}
            receipt=store.complete(receipt,"SENT",null,null);connectionState(connection,true);
        }catch(Exception ex){receipt=store.complete(receipt,"UNKNOWN","SMTP delivery outcome requires review; the same idempotency key will not resend",null);connectionState(connection,false);}
        return DeliverySupport.result(receipt);
    }
    public static void validateRequest(EmailRequest request){
        if(request.getTo()==null||request.getTo().length()>254||!request.getTo().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")||request.getSubject()==null||request.getSubject().trim().isEmpty()||request.getBody()==null||request.getBody().trim().isEmpty())throw new IllegalArgumentException("Valid recipient, subject, and body are required");
        if(request.getSubject().length()>500||request.getSubject().contains("\r")||request.getSubject().contains("\n")||request.getBody().length()>1000000||request.getCc().size()+request.getBcc().size()>100)throw new IllegalArgumentException("Email exceeds allowed size or recipient count");
        for(String address:concat(request.getCc(),request.getBcc()))if(address==null||address.length()>254||!address.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))throw new IllegalArgumentException("Invalid cc or bcc address");
    }
    private static List<String> concat(List<String> first,List<String> second){List<String> result=new ArrayList<>(first);result.addAll(second);return result;}
    private void connectionState(IntegrationConnection connection,boolean successful){try{connections.delivered(connection,successful);}catch(RuntimeException ex){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Connection status could not be refreshed for {}",connection.getProvider());}}
}
