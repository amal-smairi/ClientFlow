package com.crm.integration.security;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.*;
import java.util.*;
@Component
public class WebhookPolicy {
    private final Set<String> approvedHosts;
    public WebhookPolicy(@Value("${crm.integrations.webhook-allowed-hosts:}") String hosts) {
        Set<String> values=new HashSet<>();for(String host:hosts.split(","))if(!host.trim().isEmpty())values.add(host.trim().toLowerCase(Locale.ROOT));approvedHosts=Collections.unmodifiableSet(values);
    }
    public URI validate(String url,boolean live) {
        URI uri;
        try { uri=new URI(url); } catch(Exception ex) {throw new IllegalArgumentException("Invalid webhook URL");}
        if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getFragment()!=null||(uri.getPort()!=-1&&uri.getPort()!=443)) throw new IllegalArgumentException("Webhooks require an HTTPS URL on port 443 without credentials or fragments");
        String host=uri.getHost().toLowerCase(Locale.ROOT);
        if(host.equals("localhost")||host.endsWith(".localhost")||host.endsWith(".local")||host.endsWith(".internal")||host.equals("metadata.google.internal"))throw new IllegalArgumentException("Private webhook destinations are forbidden");
        if(host.matches("[0-9.]+")||host.contains(":")) {
            try { for(InetAddress address:InetAddress.getAllByName(host))if(!isPublic(address))throw new IllegalArgumentException("Private webhook destinations are forbidden"); }
            catch(UnknownHostException ex){throw new IllegalArgumentException("Invalid webhook address");}
        }
        if(live&&!approvedHosts.contains(host))throw new IllegalArgumentException("Webhook host is not approved by server configuration");
        return uri;
    }
    /** Used at connection time by Apache HttpClient; the validated addresses are the ones it connects to. */
    public InetAddress[] resolve(String host) throws UnknownHostException {
        if(!approvedHosts.contains(host.toLowerCase(Locale.ROOT)))throw new UnknownHostException("Unapproved webhook host");
        InetAddress[] addresses=InetAddress.getAllByName(host);
        for(InetAddress address:addresses)if(!isPublic(address))throw new UnknownHostException("Private webhook destinations are forbidden");
        return addresses;
    }
    public static boolean isPublic(InetAddress address) {
        if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isLinkLocalAddress()||address.isSiteLocalAddress()||address.isMulticastAddress())return false;
        byte[] bytes=address.getAddress();
        if(bytes.length==4) {int a=bytes[0]&255,b=bytes[1]&255;return a!=0&&a!=127&&a<224&&!(a==100&&b>=64&&b<=127)&&!(a==169&&b==254)&&!(a==192&&b==0)&&!(a==198&&(b==18||b==19));}
        return (bytes[0]&254)!=252; // IPv6 unique-local fc00::/7
    }
}
