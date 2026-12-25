package com.crm.common.security;
import com.crm.common.api.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.*;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;

class AccessContextTest {
    Map<String,Object> map(Object... values){Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)result.put(values[i].toString(),values[i+1]);return result;}
    Actor actor(AccessContext access){return new Actor(2,"company-a",Collections.singleton("ROLE_SALES"),Collections.singleton("READ_CUSTOMERS"),"user",null,access);}
    @Test void defaultsPreserveCompanyReadsAndOwnerWrites(){AccessContext c=AccessContext.EMPTY;assertEquals("ORG",c.readMode("leads"));assertEquals("OWNER",c.writeMode("leads"));assertTrue(c.canRead("leads","email"));}
    @Test void metadataOwnsItsInputsAndHonorsAliases(){List<Long> ids=new ArrayList<>(Collections.singletonList(1L));Map<String,Object> fields=map("email",map("read",false));Map<String,Object> sharing=map("activities",map("read","HIERARCHY","write","HIERARCHY"));AccessContext c=new AccessContext(map("managedUserIds",ids,"moduleSharing",sharing,"fieldPermissions",map("contacts",fields)));ids.clear();fields.clear();sharing.clear();assertTrue(c.manages(1));assertEquals("HIERARCHY",c.readMode("meetings"));assertFalse(c.canRead("customers","email"));assertFalse(c.canWrite("customers","email"));}
    @Test void invalidSharingFailsClosed(){assertThrows(ApiException.class,()->new AccessContext(map("moduleSharing",map("leads",map("read","EVERYONE")))));}
    @Test void readonlyFieldsRejectChangedValuesAndAllowEchoedDecimals(){try(ActorContext.Scope scope=ActorContext.with(actor(new AccessContext(map("fieldPermissions",map("leads",map("annualRevenue",map("write",false)))))))){assertDoesNotThrow(()->RecordAccessRules.requireFieldWrite("leads","annualRevenue",new java.math.BigDecimal("10.00"),"10"));assertThrows(ApiException.class,()->RecordAccessRules.requireFieldWrite("leads","annualRevenue",10,11));}}
    @Test void JSONMaskingHidesFieldsWithoutMutatingTheOriginalEntity(){AccessContext access=new AccessContext(map("fieldPermissions",map("contacts",map("email",map("read",false),"companyId",map("read",false)))));try(ActorContext.Scope scope=ActorContext.with(actor(access))){Map<String,Object> record=map("id",1,"companyId","company-a","email","private@example.test","firstName","Fixture");Map<String,Object> page=map("content",Collections.singletonList(record),"totalElements",1);MockHttpServletRequest request=new MockHttpServletRequest("GET","/api/v1/contacts");Object result=new FieldVisibilityAdvice(new ObjectMapper()).beforeBodyWrite(page,null,MediaType.APPLICATION_JSON,MappingJackson2HttpMessageConverter.class,new ServletServerHttpRequest(request),new ServletServerHttpResponse(new MockHttpServletResponse()));Map<?,?> masked=(Map<?,?>)((List<?>)((Map<?,?>)result).get("content")).get(0);assertFalse(masked.containsKey("email"));assertEquals("company-a",masked.get("companyId"));assertTrue(record.containsKey("email"));}}
}
