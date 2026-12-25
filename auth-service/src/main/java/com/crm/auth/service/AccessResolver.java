package com.crm.auth.service;
import com.crm.auth.dto.UserDTO;
import com.crm.auth.entity.*;
import com.crm.auth.repository.*;
import com.crm.auth.security.UserPrincipal;
import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@Service @Transactional(readOnly=true)
public class AccessResolver {
 @Autowired private AccessProfileRepository profiles;
 @Autowired private OrganizationRoleRepository roles;
 @Autowired private SharingDefaultsRepository sharing;
 @Autowired private UserRepository users;
 @Autowired private ObjectMapper json;
 public UserPrincipal principal(User user){return UserPrincipal.create(user,permissions(user));}
 public Set<String> permissions(User user){if(user.getProfileId()==null)return UserPrincipal.create(user).getPermissions();AccessProfile profile=profile(user);if(profile==null)return Collections.emptySet();Set<String> result=new HashSet<>();Object decoded=decode(profile.getPermissionsJson());if(decoded instanceof List)for(Object name:(List<?>)decoded)if(name instanceof String)result.add(name.toString());user.getPermissions().forEach(p->result.add(p.getName()));return result;}
 private AccessProfile profile(User user){AccessProfile result=user.getProfileId()==null?null:profiles.findById(user.getProfileId()).orElse(null);return result==null||result.isDeleted()||!Objects.equals(user.getCompanyId(),result.getCompanyId())?null:result;}
 public void enrich(User user,UserDTO dto){dto.setProfileId(user.getProfileId());dto.setOrganizationRoleId(user.getOrganizationRoleId());dto.setManagedUserIds(managed(user));dto.setModuleSharing(moduleSharing(user.getCompanyId()));AccessProfile profile=profile(user);boolean admin=user.getRoles().stream().anyMatch(r->r.getName()==Role.RoleName.ROLE_ADMIN);dto.setFieldPermissions(profile==null||admin?Collections.emptyMap():map(profile.getFieldPermissionsJson()));}
 public Set<Long> managed(User user){if(user.getOrganizationRoleId()==null)return Collections.emptySet();List<OrganizationRole> tree=roles.findByCompanyIdAndIsDeletedFalseOrderByName(user.getCompanyId());Set<Long> descendants=new HashSet<>();Set<Long> known=new HashSet<>();known.add(user.getOrganizationRoleId());boolean changed;
  do{changed=false;for(OrganizationRole role:tree)if(role.getParentId()!=null&&known.contains(role.getParentId())&&known.add(role.getId())){descendants.add(role.getId());changed=true;}}while(changed);
  Set<Long> result=new HashSet<>();if(!descendants.isEmpty())for(User member:users.findByCompanyId(user.getCompanyId()))if(!member.isDeleted()&&descendants.contains(member.getOrganizationRoleId())&&!user.getId().equals(member.getId()))result.add(member.getId());return result;
 }
 public Map<String,Object> moduleSharing(String company){SharingDefaults saved=sharing.findById(company).orElse(null);return saved==null?Collections.emptyMap():map(saved.getConfigurationJson());}
 public Map<String,Object> map(String input){Object value=decode(input);if(!(value instanceof Map))throw new IllegalStateException("Invalid persisted access configuration");Map<String,Object> result=new LinkedHashMap<>();((Map<?,?>)value).forEach((k,v)->result.put(k.toString(),v));return result;}
 public Object decode(String value){try{return json.readValue(value,new TypeReference<Object>(){});}catch(JsonProcessingException e){throw new IllegalStateException("Invalid persisted access configuration",e);}}
 public String encode(Object value){try{return json.writeValueAsString(value);}catch(JsonProcessingException e){throw new IllegalStateException("Access configuration could not be encoded",e);}}
 public static String canonical(String module){String key=module.toLowerCase(Locale.ROOT).replace('_','-');if(key.equals("customers"))return"contacts";if(key.equals("cases"))return"tickets";return key;}
}
