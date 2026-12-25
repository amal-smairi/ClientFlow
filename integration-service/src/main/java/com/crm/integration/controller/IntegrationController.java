package com.crm.integration.controller;
import com.crm.common.security.ActorContext;
import com.crm.integration.dto.*;
import com.crm.integration.entity.*;
import com.crm.integration.service.*;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;
import java.util.*;
@RestController @RequestMapping({"/api/integrations","/api/v1/integrations"})
public class IntegrationController {
    private final EmailService email;private final WebhookService webhook;private final ConnectionService connections;private final DeliveryStore deliveries;
    public IntegrationController(EmailService email,WebhookService webhook,ConnectionService connections,DeliveryStore deliveries){this.email=email;this.webhook=webhook;this.connections=connections;this.deliveries=deliveries;}
    private void deliveryAccess(){if(!ActorContext.current().isService())ActorContext.requireAdmin();}
    private void emailAccess(){com.crm.common.security.Actor actor=ActorContext.current();if(!actor.isService()&&!actor.isAdmin()&&!actor.can("WRITE_CUSTOMERS")&&!actor.can("WRITE_DEALS"))throw com.crm.common.api.ApiException.forbidden();}
    @PostMapping("/email/send") public Map<String,Object> sendEmail(@Valid @RequestBody EmailRequest request,@RequestHeader(value="Idempotency-Key",required=false) String key){emailAccess();if(key!=null){checkKey(request.getIdempotencyKey(),key);request.setIdempotencyKey(key);}return request.isHtml()?email.sendHtmlEmail(request):email.sendSimpleEmail(request);}
    @PostMapping("/webhook/send") public Map<String,Object> sendWebhook(@Valid @RequestBody WebhookRequest request,@RequestHeader(value="Idempotency-Key",required=false) String key){deliveryAccess();if(key!=null){checkKey(request.getIdempotencyKey(),key);request.setIdempotencyKey(key);}return webhook.sendWebhook(request);}
    private void checkKey(String body,String header){if(body!=null&&!body.equals(header))throw new IllegalArgumentException("Header and body idempotency keys must match");}
    @GetMapping("/connections") public List<IntegrationConnection> list(){return connections.list();}
    @GetMapping("/connections/{provider}") public IntegrationConnection get(@PathVariable String provider){String key=ConnectionService.canonical(provider);return connections.list().stream().filter(c->c.getProvider().equals(key)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown provider"));}
    @PutMapping("/connections/{provider}") public IntegrationConnection configure(@PathVariable String provider,@RequestBody ConnectionRequest request){return connections.configure(provider,request);}
    @PostMapping("/connections/{provider}/test") public IntegrationConnection test(@PathVariable String provider){return connections.test(provider);}
    @GetMapping("/deliveries") public List<DeliveryReceipt> deliveries(){ActorContext.requireAdmin();return deliveries.list(ActorContext.current().getCompanyId());}
    @GetMapping("/status") public Map<String,Object> status(){Map<String,Object> value=new LinkedHashMap<>();value.put("service","integration-service");value.put("liveDeliveryEnabled",connections.isLiveEnabled());value.put("connections",connections.list());value.put("capabilities",Arrays.asList("EMAIL_SMTP","WEBHOOK_HTTP"));return value;}
}
