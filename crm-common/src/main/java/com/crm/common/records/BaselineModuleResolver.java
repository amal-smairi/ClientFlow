package com.crm.common.records;
import java.util.List;
public final class BaselineModuleResolver implements ModuleResolver {
 public ModuleDefinition get(String key){return ModuleCatalog.get(key);}
 public List<ModuleDefinition> all(){return ModuleCatalog.all();}
}
