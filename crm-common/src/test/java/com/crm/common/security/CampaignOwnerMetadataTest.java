package com.crm.common.security;

import com.crm.common.records.ModuleCatalog;
import com.crm.common.records.ModuleDefinition;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CampaignOwnerMetadataTest {
 @Test void campaignCreatorStaysReadOnlyForWritersAndCanBeHiddenByFieldPolicy(){
  Actor writer=new Actor(7,"company-a",Collections.singleton("ROLE_MARKETING"),new HashSet<>(Arrays.asList("READ_CAMPAIGNS","WRITE_CAMPAIGNS")),"token");
  ModuleDefinition module=ModuleCatalog.get("campaigns").forActor(writer);
  Map<String,Object> owner=module.getFields().stream().filter(f->"createdBy".equals(f.get("key"))).findFirst().orElseThrow(AssertionError::new);
  assertEquals("user",owner.get("type"));assertEquals(Boolean.TRUE,owner.get("readOnly"));
  Map<String,Object> hidden=new LinkedHashMap<>();hidden.put("read",false);Map<String,Object> fields=new LinkedHashMap<>();fields.put("createdBy",hidden);Map<String,Object> modules=new LinkedHashMap<>();modules.put("campaigns",fields);Map<String,Object> policy=new LinkedHashMap<>();policy.put("fieldPermissions",modules);
  Actor restricted=new Actor(7,"company-a",Collections.singleton("ROLE_MARKETING"),new HashSet<>(Arrays.asList("READ_CAMPAIGNS","WRITE_CAMPAIGNS")),"token",null,new AccessContext(policy));
  assertFalse(ModuleCatalog.get("campaigns").forActor(restricted).getFields().stream().anyMatch(f->"createdBy".equals(f.get("key"))));
 }
}
