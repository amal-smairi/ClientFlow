package com.crm.integration.service;
import com.crm.common.security.ActorContext;
import com.crm.integration.dto.WebhookRequest;
import com.crm.integration.entity.*;
import com.crm.integration.security.WebhookPolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.*;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
@Service
public class WebhookService {
    private final ConnectionService connections;private final DeliveryStore store;private final ObjectMapper mapper;private final WebhookPolicy policy;
    public WebhookService(ConnectionService connections,DeliveryStore store,ObjectMapper mapper,WebhookPolicy policy){this.connections=connections;this.store=store;this.mapper=mapper.copy();this.policy=policy;}
    public Map<String,Object> sendWebhook(WebhookRequest request) {
        IntegrationConnection connection=connections.deliveryConnection("WEBHOOK");boolean live="LIVE".equals(connection.getMode());
        URI target=policy.validate(request.getUrl(),live);String method=request.getMethod()==null?"POST":request.getMethod().toUpperCase(Locale.ROOT);
        if(!Arrays.asList("GET","POST","PUT").contains(method))throw new IllegalArgumentException("Webhook method must be GET, POST, or PUT");
        for(Map.Entry<String,String> header:request.getHeaders().entrySet())if(!header.getKey().matches("[A-Za-z0-9-]{1,80}")||header.getValue()==null||header.getValue().contains("\n")||header.getValue().contains("\r")||Arrays.asList("host","cookie","content-length","transfer-encoding","connection").contains(header.getKey().toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Invalid or forbidden webhook header");
        String body;try{body=mapper.writeValueAsString(request.getPayload());}catch(com.fasterxml.jackson.core.JsonProcessingException ex){throw new IllegalArgumentException("Invalid webhook payload");}
        if(body.length()>1000000||request.getHeaders().size()>30)throw new IllegalArgumentException("Webhook payload exceeds allowed size");
        Map<String,Object> payload=new LinkedHashMap<>();payload.put("url",request.getUrl());payload.put("method",method);payload.put("headers",new TreeMap<>(request.getHeaders()));payload.put("body",new TreeMap<>(request.getPayload()));payload.put("mode",connection.getMode());
        String key=DeliverySupport.key(request.getIdempotencyKey()),hash=DeliverySupport.hash(mapper,payload),company=ActorContext.current().getCompanyId();
        DeliveryStore.Claim claim;
        try{claim=store.open(company,"WEBHOOK",key,hash,target.getHost());}
        catch(DataIntegrityViolationException ex){return DeliverySupport.result(store.sameRequest(store.find(company,key).orElseThrow(()->ex),hash));}
        if(!claim.isCreated())return DeliverySupport.result(claim.getReceipt());
        DeliveryReceipt receipt=claim.getReceipt();
        if(!live){receipt=store.complete(receipt,"SANDBOX_VALIDATED",null,null);connectionState(connection,true);return DeliverySupport.result(receipt);}
        RequestConfig config=RequestConfig.custom().setConnectTimeout(5000).setSocketTimeout(10000).setConnectionRequestTimeout(5000).setRedirectsEnabled(false).build();
        try(CloseableHttpClient client=HttpClients.custom().disableRedirectHandling().setDnsResolver(policy::resolve).setDefaultRequestConfig(config).build()) {
            RequestBuilder builder=RequestBuilder.create(method).setUri(target).setHeader("Content-Type","application/json");
            request.getHeaders().forEach(builder::setHeader);
            if(!"GET".equals(method))builder.setEntity(new StringEntity(body,StandardCharsets.UTF_8));
            try(CloseableHttpResponse response=client.execute(builder.build())) {
                int status=response.getStatusLine().getStatusCode();boolean successful=status>=200&&status<300;
                receipt=store.complete(receipt,successful?"SENT":"FAILED",successful?null:"Destination returned HTTP "+status,status);connections.delivered(connection,successful);
            }
        }catch(java.io.IOException|RuntimeException ex){receipt=store.complete(receipt,"UNKNOWN","Webhook delivery outcome requires review; automatic resend is disabled",null);connectionState(connection,false);}
        return DeliverySupport.result(receipt);
    }
    private void connectionState(IntegrationConnection connection,boolean successful){try{connections.delivered(connection,successful);}catch(RuntimeException ex){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Connection status could not be refreshed for {}",connection.getProvider());}}
}
