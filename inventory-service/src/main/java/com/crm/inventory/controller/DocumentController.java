package com.crm.inventory.controller;
import com.crm.inventory.service.*;
import com.crm.common.api.ApiException;
import com.crm.common.security.ActorContext;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/platform/records/{module}/{id}/print")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Spring-managed inventory service is retained intentionally.")
public class DocumentController {
    private final InventoryService inventory;
    public DocumentController(InventoryService inventory){this.inventory=inventory;}
    @GetMapping public ResponseEntity<String> document(@PathVariable String module,@PathVariable long id){
        if(!ActorContext.current().isAdmin()&&ActorContext.current().getAccess().hasHiddenFields(module))throw ApiException.forbidden();
        Map<String,Object> record=inventory.get(module,id);String filename=String.valueOf(record.get("documentNumber"))+".html";
        return ResponseEntity.ok().contentType(new MediaType("text","html",StandardCharsets.UTF_8))
            .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(filename,StandardCharsets.UTF_8).build().toString())
            .header("X-Content-Type-Options","nosniff")
            .header("Content-Security-Policy","default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'")
            .body(DocumentRenderer.html(module,record));
    }
}
