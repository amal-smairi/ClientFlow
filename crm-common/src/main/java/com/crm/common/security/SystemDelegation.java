package com.crm.common.security;
import java.util.*;import java.util.concurrent.Callable;
public class SystemDelegation {
 private final TokenCodec codec;private final String application;
 public SystemDelegation(TokenCodec codec,String application){this.codec=codec;this.application=application;}
 public void run(String company,Runnable work){call(company,()->{work.run();return null;});}
 public <T>T call(String company,Callable<T> work){
 String token=codec.serviceToken(company,application);
 try(ActorContext.Scope ignored=ActorContext.with(codec.decode(token))){return work.call();}
 catch(RuntimeException e){throw e;}catch(Exception e){throw new IllegalStateException("Background operation failed",e);}}
}
