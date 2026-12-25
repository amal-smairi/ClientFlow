package com.crm.common.security;
import com.crm.common.api.ApiException;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.ObjectNode;
import javax.servlet.*;import javax.servlet.http.*;import java.io.*;import java.nio.charset.StandardCharsets;
public final class TrustedRequest extends HttpServletRequestWrapper {
 private final byte[] body;
 public TrustedRequest(HttpServletRequest request,Actor actor,ObjectMapper mapper,LegacyRowGuard guard)throws IOException{
 super(request);ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;while((n=request.getInputStream().read(buffer))!=-1){if(bytes.size()+n>1048576)throw new ApiException(413,"PAYLOAD_TOO_LARGE","Request exceeds 1 MB.");bytes.write(buffer,0,n);}
 if(bytes.size()==0){body=new byte[0];return;}com.crm.common.api.JsonPayload.validate(bytes.toByteArray(),1048576,64);JsonNode node;try{node=mapper.readTree(bytes.toByteArray());}catch(com.fasterxml.jackson.core.JsonProcessingException e){throw ApiException.invalid("Request must contain valid JSON.");}
 if(node.isObject()){ObjectNode value=(ObjectNode)node;
 if(value.hasNonNull("companyId"))ActorContext.requireCompany(value.get("companyId").asText());
 boolean create="POST".equals(request.getMethod());
 if(create&&value.hasNonNull("id"))throw ApiException.invalid("IDs are assigned by the server.");
 value.put("companyId",actor.getCompanyId());
 for(String key:new String[]{"createdAt","updatedAt","deletedAt","isDeleted","deleted","createdBy","performedBy","respondedBy"})value.remove(key);
 if(create){value.put("createdBy",actor.getUserId());value.put("performedBy",actor.getUserId());value.put("respondedBy",actor.getUserId());}
 if(create&&value.hasNonNull("assignedTo")&&!actor.isAdmin()&&!actor.isService()&&value.get("assignedTo").asLong()!=actor.getUserId())throw ApiException.forbidden();
 if(guard!=null){guard.checkReference("customers",value.hasNonNull("customerId")?value.get("customerId").asText():null,actor);guard.checkReference("leads",value.hasNonNull("leadId")?value.get("leadId").asText():null,actor);guard.checkReference("accounts",value.hasNonNull("accountId")?value.get("accountId").asText():null,actor);}
 }
 body=mapper.writeValueAsBytes(node);
 }
 @Override public int getContentLength(){return body.length;}@Override public long getContentLengthLong(){return body.length;}
 @Override public ServletInputStream getInputStream(){ByteArrayInputStream input=new ByteArrayInputStream(body);return new ServletInputStream(){public int read(){return input.read();}public boolean isFinished(){return input.available()==0;}public boolean isReady(){return true;}public void setReadListener(ReadListener listener){throw new UnsupportedOperationException("Synchronous request");}};}
 @Override public BufferedReader getReader(){return new BufferedReader(new InputStreamReader(getInputStream(),StandardCharsets.UTF_8));}
}
