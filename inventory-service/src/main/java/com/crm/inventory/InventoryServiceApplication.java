package com.crm.inventory;
import org.springframework.boot.SpringApplication;import org.springframework.boot.autoconfigure.SpringBootApplication;import org.springframework.boot.autoconfigure.domain.EntityScan;
@SpringBootApplication @EntityScan(basePackages={"com.crm.inventory","com.crm.common.records.store"})
public class InventoryServiceApplication {public static void main(String[] args){SpringApplication.run(InventoryServiceApplication.class,args);}}
