package com.crm.platform;
import org.springframework.boot.SpringApplication;import org.springframework.boot.autoconfigure.SpringBootApplication;import org.springframework.boot.autoconfigure.domain.EntityScan;
@SpringBootApplication @EntityScan(basePackages={"com.crm.platform","com.crm.common.records.store"})
public class PlatformServiceApplication {public static void main(String[] args){SpringApplication.run(PlatformServiceApplication.class,args);}}
