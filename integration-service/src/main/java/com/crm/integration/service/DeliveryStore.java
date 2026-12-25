package com.crm.integration.service;
import com.crm.integration.entity.DeliveryReceipt;
import com.crm.integration.repository.DeliveryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
@Service
public class DeliveryStore {
    private final DeliveryRepository repository;
    public DeliveryStore(DeliveryRepository repository) { this.repository=repository; }
    public static final class Claim {
        private final DeliveryReceipt receipt; private final boolean created;
        @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="This internal unit-of-work wrapper intentionally shares the JPA entity across delivery transactions.")
        public Claim(DeliveryReceipt receipt,boolean created) { this.receipt=receipt;this.created=created; }
        @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP",justification="Only delivery services consume this JPA entity; HTTP responses expose a separate receipt result.")
        public DeliveryReceipt getReceipt() { return receipt; } public boolean isCreated() { return created; }
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public Claim open(String company,String provider,String key,String hash,String target) {
        Optional<DeliveryReceipt> existing=repository.findByCompanyIdAndIdempotencyKey(company,key);
        if(existing.isPresent()) return new Claim(sameRequest(existing.get(),hash),false);
        DeliveryReceipt receipt=new DeliveryReceipt();receipt.setCompanyId(company);receipt.setProvider(provider);receipt.setIdempotencyKey(key);receipt.setRequestHash(hash);receipt.setTarget(target);
        return new Claim(repository.saveAndFlush(receipt),true);
    }
    public Optional<DeliveryReceipt> find(String company,String key) { return repository.findByCompanyIdAndIdempotencyKey(company,key); }
    public DeliveryReceipt sameRequest(DeliveryReceipt receipt,String hash) { if(!receipt.getRequestHash().equals(hash)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Idempotency key already belongs to a different request");return receipt; }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public DeliveryReceipt complete(DeliveryReceipt receipt,String status,String error,Integer httpStatus) {
        receipt.setStatus(status);receipt.setErrorMessage(error);receipt.setHttpStatus(httpStatus);receipt.setCompletedAt(LocalDateTime.now(java.time.ZoneOffset.UTC));return repository.saveAndFlush(receipt);
    }
    public List<DeliveryReceipt> list(String company) { return repository.findTop100ByCompanyIdOrderByCreatedAtDesc(company); }
}
