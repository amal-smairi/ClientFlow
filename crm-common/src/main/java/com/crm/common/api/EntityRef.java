package com.crm.common.api;
import java.io.Serializable;
import java.util.Objects;
public final class EntityRef implements Serializable {
 private static final long serialVersionUID=1L;
 private final String module;private final Long id;
 public EntityRef(String module,Long id){if(module==null||!module.matches("[a-z][a-z0-9-]{0,63}")||id==null||id<=0)throw ApiException.invalid("A valid module and record ID are required.");this.module=module;this.id=id;}
 public String getModule(){return module;}public Long getId(){return id;}
 @Override public boolean equals(Object x){if(!(x instanceof EntityRef))return false;EntityRef r=(EntityRef)x;return module.equals(r.module)&&id.equals(r.id);}
 @Override public int hashCode(){return Objects.hash(module,id);}
}
