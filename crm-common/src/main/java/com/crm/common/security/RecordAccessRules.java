package com.crm.common.security;

import com.crm.common.api.ApiException;
import java.util.*;
import javax.persistence.EntityManager;

/** Shared row rules used by canonical JPA and configurable record stores. */
public final class RecordAccessRules {
    private RecordAccessRules(){}
    public static void requireRead(EntityManager em,String module,long id,Object owner) {
        Actor actor=ActorContext.current();
        if(actor.isAdmin()||"ORG".equals(actor.getAccess().readMode(module))||owns(actor,module,owner,false)||shared(em,module,false).contains(id))return;
        throw ApiException.notFound();
    }
    public static void requireWrite(EntityManager em,String module,long id,Object owner) {
        Actor actor=ActorContext.current();
        if(actor.isAdmin()||owns(actor,module,owner,true)||shared(em,module,true).contains(id))return;
        throw ApiException.forbidden();
    }
    public static boolean owns(Actor actor,String module,Object owner,boolean write) {
        if(!(owner instanceof Number))return false;
        return actor.getAccess().owners(module,write,actor.getUserId()).contains(((Number)owner).longValue());
    }
    public static Set<Long> shared(EntityManager em,String module,boolean write) {
        Actor actor=ActorContext.current();Set<Long> ids=new HashSet<>();
        String sql="SELECT record_id FROM crm_record_shares WHERE company_id=:company AND module_key=:module AND user_id=:user"+(write?" AND access_level='WRITE'":"");
        List<?> rows=em.createNativeQuery(sql).setParameter("company",actor.getCompanyId()).setParameter("module",module).setParameter("user",actor.getUserId()).setMaxResults(10001).getResultList();
        if(rows.size()>10000)throw new ApiException(503,"SHARING_LIMIT","The record-sharing query exceeded its supported bound.");
        for(Object value:rows)ids.add(((Number)value).longValue());return ids;
    }
    public static void requireFieldWrite(String module,String field,Object previous,Object value) {
        if(ActorContext.current().canWriteField(module,field)||ActorContext.current().canReadField(module,field)&&same(previous,value))return;
        throw new ApiException(403,"FIELD_FORBIDDEN","You do not have permission to change "+field+".");
    }
    private static boolean same(Object a,Object b){
        if(a instanceof Number&&(b instanceof Number||b instanceof String))try{return new java.math.BigDecimal(a.toString()).compareTo(new java.math.BigDecimal(b.toString()))==0;}catch(NumberFormatException ignored){return false;}
        if(a==null&&b instanceof String&&((String)b).isEmpty())return true;
        return Objects.equals(a,b);
    }
}
