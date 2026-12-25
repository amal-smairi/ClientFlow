package com.crm.integration.service;
import com.crm.integration.entity.EmailSuppression;
import com.crm.integration.repository.EmailSuppressionRepository;
import com.crm.common.api.ApiException;
import com.crm.common.security.ActorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The repository is an injected Spring Data proxy.")
public class EmailSuppressionService {
 private final EmailSuppressionRepository repository;
 public EmailSuppressionService(EmailSuppressionRepository repository){this.repository=repository;}
 public boolean blocked(String company,Collection<String> addresses){List<String> normalized=new ArrayList<>();for(String address:addresses)normalized.add(normalize(address));return repository.existsByCompanyIdAndEmailIn(company,normalized);}
 @Transactional public EmailSuppression add(String email,String reason){if(!ActorContext.current().isService())ActorContext.requireAdmin();String normalized=normalize(email);String company=ActorContext.current().getCompanyId();EmailSuppression value=repository.findByCompanyIdAndEmail(company,normalized).orElseGet(EmailSuppression::new);if(value.getId()!=null)return value;value.setCompanyId(company);value.setEmail(normalized);value.setReason(reason==null?"UNSUBSCRIBED":reason.substring(0,Math.min(100,reason.length())));value.setCreatedBy(ActorContext.current().getUserId());return repository.saveAndFlush(value);}
 public List<EmailSuppression> list(){ActorContext.requireAdmin();return repository.findTop100ByCompanyIdOrderByCreatedAtDesc(ActorContext.current().getCompanyId());}
 @Transactional public void remove(long id){ActorContext.requireAdmin();EmailSuppression s=repository.findByIdAndCompanyId(id,ActorContext.current().getCompanyId()).orElseThrow(ApiException::notFound);repository.delete(s);}
 public static String normalize(String email){if(email==null||email.length()>254||!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))throw ApiException.invalid("A valid email address is required.");return email.trim().toLowerCase(Locale.ROOT);}
}
