package com.crm.auth.controller;
import com.crm.auth.dto.UserDTO;
import com.crm.auth.service.AccessConfigurationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping({"/api/auth","/api/v1/auth"})
public class AccessConfigurationController {
 @Autowired private AccessConfigurationService access;
 @GetMapping("/profiles") public List<Map<String,Object>> profiles(){return access.profiles();}
 @PostMapping("/profiles") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> createProfile(@RequestBody Map<String,Object> body){return access.createProfile(body);}
 @PutMapping("/profiles/{id}") public Map<String,Object> updateProfile(@PathVariable long id,@RequestBody Map<String,Object> body){return access.updateProfile(id,body);}
 @DeleteMapping("/profiles/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void deleteProfile(@PathVariable long id){access.deleteProfile(id);}
 @GetMapping("/organization-roles") public List<Map<String,Object>> roles(){return access.organizationRoles();}
 @PostMapping("/organization-roles") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> createRole(@RequestBody Map<String,Object> body){return access.createRole(body);}
 @PutMapping("/organization-roles/{id}") public Map<String,Object> updateRole(@PathVariable long id,@RequestBody Map<String,Object> body){return access.updateRole(id,body);}
 @DeleteMapping("/organization-roles/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void deleteRole(@PathVariable long id){access.deleteRole(id);}
 @PutMapping("/users/{id}/access-profile") public UserDTO assign(@PathVariable long id,@RequestBody Map<String,Object> body){return access.assign(id,body);}
 @GetMapping("/sharing-defaults") public Map<String,Object> sharing(){return access.sharing();}
 @PutMapping("/sharing-defaults") public Map<String,Object> sharing(@RequestBody Map<String,Object> body){return access.updateSharing(body);}
 @GetMapping("/permissions") public List<Map<String,Object>> permissions(){return access.permissionCatalog();}
 @GetMapping("/access-audit") public Map<String,Object> audit(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size){return access.audit(page,size);}
}
