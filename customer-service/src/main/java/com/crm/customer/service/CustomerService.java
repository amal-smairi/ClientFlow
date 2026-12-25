package com.crm.customer.service;
import com.crm.customer.dto.CustomerDTO;
import com.crm.customer.entity.Customer;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.*;
/** Compatibility adapter; both URL versions use the same scoped operations and data. */
@Service public class CustomerService {
 @Autowired private CustomerRecords records;
 @Autowired private ObjectMapper json;
 public Customer createCustomer(CustomerDTO dto){return (Customer)records.create("contacts",values(dto));}
 public List<Customer> getAllCustomers(String company){return records.legacyList("contacts",company,null).stream().map(Customer.class::cast).collect(Collectors.toList());}
 public Customer getCustomerById(Long id){return (Customer)records.find("contacts",id);}
 public List<Customer> searchCustomers(String company,String keyword){return records.legacyList("contacts",company,keyword).stream().map(Customer.class::cast).collect(Collectors.toList());}
 public List<Customer> getCustomersByStatus(String company,String status){return getAllCustomers(company).stream().filter(c->c.getStatus().name().equalsIgnoreCase(status)).collect(Collectors.toList());}
 public Customer updateCustomer(Long id,CustomerDTO dto){return (Customer)records.update("contacts",id,values(dto));}
 public void deleteCustomer(Long id){records.delete("contacts",id);}
 private Map<String,Object> values(CustomerDTO dto){Map<String,Object> values=json.convertValue(dto,new TypeReference<Map<String,Object>>(){});values.values().removeIf(Objects::isNull);return values;}
}
