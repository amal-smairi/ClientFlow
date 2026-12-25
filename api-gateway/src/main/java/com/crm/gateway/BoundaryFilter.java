package com.crm.gateway;
import org.springframework.cloud.gateway.filter.*;import org.springframework.core.Ordered;import org.springframework.stereotype.Component;
import org.springframework.http.*;import org.springframework.web.server.ServerWebExchange;import reactor.core.publisher.Mono;import java.util.*;
@Component public class BoundaryFilter implements GlobalFilter,Ordered {
 public int getOrder(){return -200;}
 public Mono<Void> filter(ServerWebExchange exchange,GatewayFilterChain chain){
 String path=exchange.getRequest().getURI().getPath();HttpMethod method=exchange.getRequest().getMethod();
 boolean publicPath=path.equals("/api/auth/bootstrap")||path.equals("/api/v1/auth/bootstrap")||path.matches("/api/(v1/)?auth/(login|register|forgot-password|reset-password|invitations/accept)")||path.equals("/api/v1/public/inquiries")||path.equals("/api/v1/public/campaigns/unsubscribe")||path.startsWith("/api/v1/public/forms/");
 if(method==HttpMethod.OPTIONS){exchange.getResponse().setStatusCode(HttpStatus.NO_CONTENT);return exchange.getResponse().setComplete();}
 if(path.startsWith("/api/")&&!publicPath){String authorization=exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);if(authorization==null||!authorization.startsWith("Bearer ")){exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);return exchange.getResponse().setComplete();}}
 return chain.filter(exchange.mutate().request(exchange.getRequest().mutate().headers(headers->{for(String name:new ArrayList<>(headers.keySet())){String key=name.toLowerCase(Locale.ROOT);if(key.startsWith("x-user")||key.startsWith("x-company")||key.startsWith("x-tenant")||key.equals("x-roles")||key.equals("x-permissions"))headers.remove(name);}}).build()).build());
 }
}
