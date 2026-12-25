package com.crm.analytics.report;

import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed signing and fresh-authentication collaborators.")
public class ScheduledReportAccess {
    private final SystemDelegation system;
    private final ActorVerifier verifier;
    private final RestTemplate http;
    private final String auth;

    public ScheduledReportAccess(SystemDelegation system, ActorVerifier verifier, Environment environment) {
        this.system = system;
        this.verifier = verifier;
        auth = environment.getProperty("AUTH_SERVICE_URL", "http://localhost:8081");
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        http = new RestTemplate(factory);
    }

    public Actor fresh(String company, long user, long report) {
        return system.call(company, () -> {
            Map<String,Object> body = new LinkedHashMap<>();
            body.put("companyId", company);
            body.put("userId", user);
            body.put("method", "GET");
            body.put("path", "/api/v1/analytics/reports/" + report + "/run");
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(ActorContext.current().getBearerToken());
            headers.setContentType(MediaType.APPLICATION_JSON);
            Map<?,?> response;
            try {
                response = http.exchange(auth + "/api/auth/internal/delegations", HttpMethod.POST,
                        new HttpEntity<>(body, headers), Map.class).getBody();
            } catch (HttpStatusCodeException error) {
                if (error.getRawStatusCode() == 401 || error.getRawStatusCode() == 403) throw ApiException.forbidden();
                throw new ApiException(503,"REPORT_AUTH_UNAVAILABLE","Export authorization is temporarily unavailable.");
            } catch (RestClientException error) {
                throw new ApiException(503,"REPORT_AUTH_UNAVAILABLE","Export authorization is temporarily unavailable.");
            }
            if (response == null || !(response.get("token") instanceof String)) {
                throw new ApiException(503,"REPORT_AUTH_INVALID","Export authorization could not be validated.");
            }
            Actor actor = verifier.verify(response.get("token").toString());
            if (!actor.isAdmin() || actor.getUserId() != user || !company.equals(actor.getCompanyId())) {
                throw ApiException.forbidden();
            }
            return actor;
        });
    }
}
