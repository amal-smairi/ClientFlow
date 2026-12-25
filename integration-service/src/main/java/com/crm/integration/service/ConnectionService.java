package com.crm.integration.service;
import com.crm.common.security.ActorContext;
import com.crm.integration.dto.ConnectionRequest;
import com.crm.integration.entity.IntegrationConnection;
import com.crm.integration.repository.ConnectionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
@Service
public class ConnectionService {
    private final ConnectionRepository connections;
    private final boolean liveEnabled;
    private final String smtpHost,smtpUsername,smtpFrom,webhookHosts;
    @Value("${CRM_AI_LIVE_ENABLED:false}") private boolean aiLiveEnabled;
    @Value("${CRM_AI_OPENAI_API_KEY:}") private String aiKey;
    @Value("${CRM_AI_MODEL:}") private String aiModel;
    public static final List<String> PROVIDERS=Collections.unmodifiableList(Arrays.asList("SMTP","WEBHOOK","GOOGLE_CALENDAR","MICROSOFT_CALENDAR","WHATSAPP","TELEPHONY","LLM"));
    public ConnectionService(ConnectionRepository connections,
            @Value("${crm.integrations.live-enabled:false}") boolean liveEnabled,
            @Value("${spring.mail.host:}") String smtpHost,@Value("${spring.mail.username:}") String smtpUsername,
            @Value("${crm.integrations.smtp.from:}") String smtpFrom,@Value("${crm.integrations.webhook-allowed-hosts:}") String webhookHosts) {
        this.connections=connections;this.liveEnabled=liveEnabled;this.smtpHost=smtpHost;this.smtpUsername=smtpUsername;this.smtpFrom=smtpFrom;this.webhookHosts=webhookHosts;
    }
    private String company() { return ActorContext.current().getCompanyId(); }
    public List<IntegrationConnection> list() {
        ActorContext.requireAdmin(); List<IntegrationConnection> result=new ArrayList<>();
        for(String provider:PROVIDERS) result.add(connections.findByCompanyIdAndProvider(company(),provider).orElseGet(()->disconnected(company(),provider)));
        return result;
    }
    @Transactional public IntegrationConnection configure(String provider,ConnectionRequest request) {
        ActorContext.requireAdmin(); provider=canonical(provider);
        if(request==null || !("SANDBOX".equals(request.getMode()) || "LIVE".equals(request.getMode()))) throw new IllegalArgumentException("mode must be SANDBOX or LIVE");
        if(request.isEnabled() && !implemented(provider)) throw new IllegalArgumentException("This provider adapter is not implemented; its connection remains disconnected");
        if(request.isEnabled() && "LIVE".equals(request.getMode())) requireLiveConfiguration(provider);
        IntegrationConnection value=connections.findByCompanyIdAndProvider(company(),provider).orElse(disconnected(company(),provider));
        value.setMode(request.getMode());value.setEnabled(request.isEnabled());value.setState(request.isEnabled()&&"SANDBOX".equals(request.getMode())?"SANDBOX_READY":"DISCONNECTED");
        value.setLastTestedAt(null);value.setLastError(null); return connections.save(value);
    }
    @Transactional public IntegrationConnection test(String provider) {
        ActorContext.requireAdmin(); provider=canonical(provider);
        IntegrationConnection value=connections.findByCompanyIdAndProvider(company(),provider).orElse(disconnected(company(),provider));
        value.setLastTestedAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
        if(!value.isEnabled()) { value.setState("DISCONNECTED");value.setLastError("Enable the connection before testing"); }
        else if("SANDBOX".equals(value.getMode())) {value.setState("SANDBOX_READY");value.setLastError(null);}
        else { value.setState("DISCONNECTED");value.setLastError("Live configuration exists; connection is verified only after a successful delivery"); }
        return connections.save(value);
    }
    public IntegrationConnection deliveryConnection(String provider) {
        provider=canonical(provider);
        IntegrationConnection value=connections.findByCompanyIdAndProvider(company(),provider).orElse(disconnected(company(),provider));
        if(!value.isEnabled()) throw new IllegalArgumentException("Enable the "+provider+" connection in Integrations first");
        if(!implemented(provider)) throw new IllegalArgumentException("Provider adapter is not implemented");
        if("LIVE".equals(value.getMode())) requireLiveConfiguration(provider);
        return value;
    }
    public IntegrationConnection current(String provider){String key=canonical(provider);return connections.findByCompanyIdAndProvider(company(),key).orElseGet(()->disconnected(company(),key));}
    public boolean isLiveEnabled() { return liveEnabled; }
    public String getSmtpFrom() { return smtpFrom; }
    @Transactional public void delivered(IntegrationConnection connection, boolean successful) {
        String state="SANDBOX".equals(connection.getMode())?"SANDBOX_READY":successful?"CONNECTED":"ERROR";
        connections.deliveryState(connection.getId(),connection.getMode(),state,LocalDateTime.now(java.time.ZoneOffset.UTC),successful?null:"Delivery failed; inspect the delivery receipt");
    }
    private void requireLiveConfiguration(String provider) {
        if("LLM".equals(provider)){if(!aiLiveEnabled||blank(aiKey)||blank(aiModel))throw new IllegalArgumentException("Configure the AI live flag, API key and model on the server first");return;}
        if(!liveEnabled) throw new IllegalArgumentException("Live delivery is disabled by server configuration");
        if("SMTP".equals(provider) && (blank(smtpHost)||blank(smtpUsername)||blank(smtpFrom))) throw new IllegalArgumentException("SMTP host, username, and sender must be configured on the server");
        if("WEBHOOK".equals(provider) && blank(webhookHosts)) throw new IllegalArgumentException("No approved webhook hosts are configured on the server");
    }
    public static boolean implemented(String provider) { return "SMTP".equals(provider)||"WEBHOOK".equals(provider)||"LLM".equals(provider); }
    private static boolean blank(String value) { return value==null||value.trim().isEmpty(); }
    public static String canonical(String provider) { String value=provider==null?"":provider.toUpperCase(Locale.ROOT);if(!PROVIDERS.contains(value))throw new IllegalArgumentException("Unknown integration provider");return value; }
    private static IntegrationConnection disconnected(String company,String provider) {
        IntegrationConnection value=new IntegrationConnection();value.setCompanyId(company);value.setProvider(provider);value.setLabel(provider.replace('_',' '));
        if(!implemented(provider))value.setLastError("Adapter not implemented");return value;
    }
}
