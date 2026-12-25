package com.crm.integration;
import com.crm.integration.security.WebhookPolicy;
import org.junit.jupiter.api.Test;
import java.net.InetAddress;
import static org.junit.jupiter.api.Assertions.*;
class WebhookPolicyTest {
    private final WebhookPolicy policy=new WebhookPolicy("hooks.example.com,8.8.8.8");
    @Test void rejectsPrivateAndMetadataDestinations(){for(String target:new String[]{"https://127.0.0.1/path","https://10.0.0.1","https://169.254.169.254/latest/meta-data","https://100.64.0.1","https://[::1]","https://[fd00::1]","https://metadata.google.internal","https://localhost"})assertThrows(IllegalArgumentException.class,()->policy.validate(target,true),target);}
    @Test void rejectsCredentialsPortsAndUnsafeSchemes(){for(String target:new String[]{"http://hooks.example.com","https://user:secret@hooks.example.com","https://hooks.example.com:8080/","file:///etc/passwd","https://hooks.example.com/#secret"})assertThrows(IllegalArgumentException.class,()->policy.validate(target,false),target);}
    @Test void liveTargetsRequireExplicitHostApproval(){assertThrows(IllegalArgumentException.class,()->policy.validate("https://unapproved.example.com",true));assertEquals("hooks.example.com",policy.validate("https://hooks.example.com/callback",true).getHost());}
    @Test void rejectsUniqueLocalAndSharedAddressSpaceAtDnsResolutionBoundary()throws Exception{assertFalse(WebhookPolicy.isPublic(InetAddress.getByName("fc00::1")));assertFalse(WebhookPolicy.isPublic(InetAddress.getByName("100.64.0.2")));assertFalse(WebhookPolicy.isPublic(InetAddress.getByName("198.18.0.1")));assertTrue(WebhookPolicy.isPublic(InetAddress.getByName("8.8.8.8")));}
}
