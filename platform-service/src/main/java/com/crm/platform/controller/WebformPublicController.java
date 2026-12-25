package com.crm.platform.controller;

import com.crm.common.api.*;
import com.crm.platform.service.WebformService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.charset.*;
import java.util.*;
import javax.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Anonymous capability endpoint: bounded JSON in, coarse opaque receipts out. */
@RestController
@RequestMapping("/api/v1/public/forms")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed JSON and public-capability collaborators are retained intentionally.")
public class WebformPublicController {
 private final WebformService forms;private final ObjectMapper json;
 public WebformPublicController(WebformService forms,ObjectMapper json){this.forms=forms;this.json=json;}
 @GetMapping("/{token}") public ResponseEntity<Map<String,Object>> get(@PathVariable String token,HttpServletRequest request){return response(forms.publicDefinition(token,request.getRemoteAddr()),HttpStatus.OK);}
 @PostMapping("/{token}") public ResponseEntity<Map<String,Object>> submit(@PathVariable String token,HttpServletRequest request)throws IOException{
  String content=request.getContentType();MediaType type;try{type=content==null?null:MediaType.parseMediaType(content);}catch(IllegalArgumentException invalid){type=null;}if(type==null||!"application".equals(type.getType())||!"json".equals(type.getSubtype())||type.getCharset()!=null&&!StandardCharsets.UTF_8.equals(type.getCharset()))throw new ApiException(415,"UNSUPPORTED_MEDIA_TYPE","Use application/json encoded as UTF-8.");
  Enumeration<String> keys=request.getHeaders("Idempotency-Key");String key=keys.hasMoreElements()?keys.nextElement():null;if(keys.hasMoreElements())throw ApiException.invalid("Supply one Idempotency-Key.");
  byte[] bytes=read(request.getInputStream());JsonPayload.validate(bytes,32768,24);Map<String,Object> body;
  try{String decoded=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString();body=json.readValue(decoded,new TypeReference<Map<String,Object>>(){});if(body==null)throw new IOException("Empty request");}catch(IOException|IllegalArgumentException invalid){throw ApiException.invalid("Submit a valid JSON object.");}
  return response(forms.submit(token,request.getRemoteAddr(),key,body),HttpStatus.ACCEPTED);
 }
 @GetMapping("/{token}/submissions/{receipt}") public ResponseEntity<Map<String,Object>> receipt(@PathVariable String token,@PathVariable String receipt,HttpServletRequest request){return response(forms.publicReceipt(token,receipt,request.getRemoteAddr()),HttpStatus.OK);}
 private byte[] read(InputStream input)throws IOException{ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int count;while((count=input.read(buffer))!=-1){if(output.size()+count>32768)throw new ApiException(413,"PAYLOAD_TOO_LARGE","The form submission is too large.");output.write(buffer,0,count);}return output.toByteArray();}
 private ResponseEntity<Map<String,Object>> response(Map<String,Object> body,HttpStatus status){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).header("Referrer-Policy","no-referrer").body(body);}
}
