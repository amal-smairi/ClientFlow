package com.crm.common.records;
import java.util.*;
/** Tenant-aware published schema provider; baseline services use the fixed catalog. */
public interface ModuleResolver {
 ModuleDefinition get(String key);
 List<ModuleDefinition> all();
 default void validate(String module,Map<String,Object> values){}
}
