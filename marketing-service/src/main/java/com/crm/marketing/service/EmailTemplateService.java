package com.crm.marketing.service;
import com.crm.marketing.entity.EmailTemplate;
import com.crm.marketing.repository.EmailTemplateRepository;
import com.crm.common.api.*;
import com.crm.common.security.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
/** Legacy adapter only; new template configuration lives in the platform record API. */
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The repository is a shared Spring Data proxy.")
public class EmailTemplateService {
 private final EmailTemplateRepository repository;
 public EmailTemplateService(EmailTemplateRepository repository){this.repository=repository;}
 @Transactional public EmailTemplate createTemplate(EmailTemplate input){ActorContext.requirePermission("WRITE_CAMPAIGNS");ActorContext.requireCompany(input.getCompanyId());EmailTemplate result=new EmailTemplate();apply(result,input);result.setCreatedBy(ActorContext.current().getUserId());result.setCompanyId(ActorContext.current().getCompanyId());return repository.save(result);}
 public List<EmailTemplate> getAllActiveTemplates(String companyId){ActorContext.requirePermission("READ_CAMPAIGNS");ActorContext.requireCompany(companyId);return repository.findByCompanyIdAndActiveTrue(ActorContext.current().getCompanyId());}
 public List<EmailTemplate> getTemplatesByCategory(String companyId,String category){return getAllActiveTemplates(companyId).stream().filter(t->Objects.equals(t.getCategory(),category)).collect(java.util.stream.Collectors.toList());}
 public EmailTemplate getTemplateById(Long id){ActorContext.requirePermission("READ_CAMPAIGNS");EmailTemplate result=repository.findById(id).orElseThrow(ApiException::notFound);if(!ActorContext.current().getCompanyId().equals(result.getCompanyId()))throw ApiException.notFound();return result;}
 @Transactional public EmailTemplate updateTemplate(Long id,EmailTemplate input){EmailTemplate existing=getTemplateById(id);writable(existing);ActorContext.requireCompany(input.getCompanyId());apply(existing,input);return repository.save(existing);}
 @Transactional public void deleteTemplate(Long id){EmailTemplate result=getTemplateById(id);writable(result);result.setActive(false);repository.flush();}
 private void writable(EmailTemplate t){ActorContext.requirePermission("WRITE_CAMPAIGNS");if(!ActorContext.current().isAdmin()&&!Objects.equals(t.getCreatedBy(),ActorContext.current().getUserId()))throw ApiException.forbidden();}
 private void apply(EmailTemplate to,EmailTemplate from){if(from.getName()==null||from.getName().trim().isEmpty()||from.getName().length()>200||from.getSubject()==null||from.getSubject().trim().isEmpty()||from.getSubject().length()>200||from.getBody()==null||from.getBody().trim().isEmpty()||from.getBody().length()>16000||from.getCategory()!=null&&from.getCategory().length()>50)throw ApiException.invalid("Template name, subject and body are required and must fit the field limits.");to.setName(from.getName());to.setSubject(from.getSubject());to.setBody(from.getBody());to.setCategory(from.getCategory());to.setActive(from.isActive());}
}
