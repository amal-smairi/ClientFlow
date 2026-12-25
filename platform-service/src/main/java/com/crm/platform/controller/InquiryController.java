package com.crm.platform.controller;
import com.crm.platform.entity.PublicInquiry;import com.crm.platform.service.OrganizationService;import com.crm.common.api.ApiException;
import org.springframework.web.bind.annotation.*;import org.springframework.transaction.annotation.Transactional;import javax.persistence.*;import java.time.*;import java.util.*;import java.util.concurrent.ConcurrentHashMap;import javax.servlet.http.HttpServletRequest;
@RestController @Transactional
public class InquiryController {
 @PersistenceContext private EntityManager em;private final OrganizationService organizations;private final Map<String,Deque<Long>> requests=new ConcurrentHashMap<>();
 public InquiryController(OrganizationService organizations){this.organizations=organizations;}
 @PostMapping("/api/v1/public/inquiries") public Map<String,Object> submit(@RequestBody Map<String,Object> data,HttpServletRequest request){
 String remote=request.getRemoteAddr();long now=System.currentTimeMillis();if(requests.size()>10000)requests.entrySet().removeIf(e->e.getValue().isEmpty()||e.getValue().peekLast()<now-600000);
 Deque<Long> window=requests.computeIfAbsent(remote,k->new ArrayDeque<>());synchronized(window){while(!window.isEmpty()&&window.peekFirst()<now-600000)window.removeFirst();if(window.size()>=5)throw new ApiException(429,"RATE_LIMITED","Please wait before sending another inquiry.");window.addLast(now);}
 if(!Boolean.TRUE.equals(data.get("consent")))throw ApiException.invalid("Consent is required to submit this inquiry.");
 PublicInquiry inquiry=new PublicInquiry();inquiry.companyId=organizations.publicCompany();inquiry.firstName=OrganizationService.text(data,"firstName",100,true);inquiry.lastName=OrganizationService.text(data,"lastName",100,false);inquiry.email=OrganizationService.text(data,"email",254,true);if(!inquiry.email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))throw ApiException.invalid("A valid email address is required.");inquiry.subject=OrganizationService.text(data,"subject",200,true);inquiry.message=OrganizationService.text(data,"message",8000,true);inquiry.consent=true;inquiry.createdAt=LocalDateTime.now(ZoneOffset.UTC);em.persist(inquiry);em.flush();Map<String,Object> out=new LinkedHashMap<>();out.put("id",inquiry.id);out.put("message","Your inquiry has been received.");return out;
 }
 @GetMapping("/api/v1/platform/inquiries/{id}") public PublicInquiry detail(@PathVariable long id){com.crm.common.security.ActorContext.requirePermission("READ_INQUIRIES");PublicInquiry inquiry=em.find(PublicInquiry.class,id);if(inquiry==null||!inquiry.companyId.equals(com.crm.common.security.ActorContext.current().getCompanyId()))throw ApiException.notFound();return inquiry;}
 @GetMapping("/api/v1/platform/inquiries") public List<PublicInquiry> list(){com.crm.common.security.ActorContext.requirePermission("READ_INQUIRIES");return em.createQuery("select i from PublicInquiry i where i.companyId=:company order by i.createdAt desc",PublicInquiry.class).setParameter("company",com.crm.common.security.ActorContext.current().getCompanyId()).setMaxResults(100).getResultList();}
}
