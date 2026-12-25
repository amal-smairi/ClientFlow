package com.crm.common.security;
import com.crm.common.api.ApiException;
public final class ActorContext {
 private static final ThreadLocal<Actor> CURRENT=new ThreadLocal<>();
 private ActorContext(){}
 public static Actor current(){Actor actor=CURRENT.get();if(actor==null)throw new ApiException(401,"UNAUTHENTICATED","Sign in to continue.");return actor;}
 public static Actor optional(){return CURRENT.get();}
 public static void requireCompany(String company){if(company!=null&&!current().getCompanyId().equals(company))throw ApiException.forbidden();}
 public static void requirePermission(String permission){if(!current().can(permission))throw ApiException.forbidden();}
 public static void requireAdmin(){if(!current().isAdmin())throw ApiException.forbidden();}
 public static Scope with(Actor actor){Actor old=CURRENT.get();CURRENT.set(actor);return new Scope(old);}
 public static final class Scope implements AutoCloseable {private final Actor previous;private boolean closed;private Scope(Actor actor){previous=actor;}public void close(){if(!closed){if(previous==null)CURRENT.remove();else CURRENT.set(previous);closed=true;}}}
}
