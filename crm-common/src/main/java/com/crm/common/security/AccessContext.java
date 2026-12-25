package com.crm.common.security;

import com.crm.common.api.ApiException;
import java.util.*;

/** Fresh access metadata supplied by the trusted authentication service. */
public final class AccessContext {
    public static final AccessContext EMPTY=new AccessContext(Collections.emptyMap());
    private final Set<Long> managed=new HashSet<>();
    private final Map<String,String> reads=new HashMap<>(),writes=new HashMap<>();
    private final Map<String,Map<String,Boolean>> readable=new HashMap<>(),writable=new HashMap<>();

    public AccessContext(Map<?,?> input) {
        Object users=input.get("managedUserIds");
        if(users instanceof Collection)for(Object id:(Collection<?>)users){if(!(id instanceof Number)||((Number)id).longValue()<1||managed.size()>10000)throw invalid();managed.add(((Number)id).longValue());}
        Object sharing=input.get("moduleSharing");
        if(sharing instanceof Map)for(Map.Entry<?,?> entry:((Map<?,?>)sharing).entrySet()) {
            if(!(entry.getValue() instanceof Map))throw invalid();
            Map<?,?> rule=(Map<?,?>)entry.getValue();String module=entry.getKey().toString();
            String read=rule.get("read")==null?"ORG":rule.get("read").toString();
            String write=rule.get("write")==null?"OWNER":rule.get("write").toString();
            if(!Arrays.asList("ORG","OWNER","HIERARCHY").contains(read)||!Arrays.asList("OWNER","HIERARCHY").contains(write))throw invalid();
            reads.put(module,read);writes.put(module,write);
        }
        Object fields=input.get("fieldPermissions");
        if(fields instanceof Map)for(Map.Entry<?,?> module:((Map<?,?>)fields).entrySet()) {
            if(!(module.getValue() instanceof Map))throw invalid();
            Map<String,Boolean> read=new HashMap<>(),write=new HashMap<>();
            for(Map.Entry<?,?> field:((Map<?,?>)module.getValue()).entrySet()) {
                if(!(field.getValue() instanceof Map))throw invalid();Map<?,?> rule=(Map<?,?>)field.getValue();
                boolean canRead=!Boolean.FALSE.equals(rule.get("read"));boolean canWrite=canRead&&!Boolean.FALSE.equals(rule.get("write"));
                read.put(field.getKey().toString(),canRead);write.put(field.getKey().toString(),canWrite);
            }
            readable.put(module.getKey().toString(),read);writable.put(module.getKey().toString(),write);
        }
    }
    public boolean manages(long id){return managed.contains(id);}
    public Set<Long> owners(String module,boolean write,long self){Set<Long> ids=new HashSet<>();ids.add(self);if("HIERARCHY".equals(write?writeMode(module):readMode(module)))ids.addAll(managed);return ids;}
    private static <T>T lookup(Map<String,T> map,String module,T fallback){
        if(map.containsKey(module))return map.get(module);
        String alias=module.equals("customers")?"contacts":module.equals("cases")?"tickets":module.equals("tickets")?"cases":Arrays.asList("tasks","meetings","calls").contains(module)?"activities":module;
        return map.getOrDefault(alias,fallback);
    }
    public String readMode(String module){return lookup(reads,module,"ORG");}
    public String writeMode(String module){return lookup(writes,module,"OWNER");}
    public boolean canRead(String module,String field){return lookup(readable,module,Collections.emptyMap()).getOrDefault(field,true);}
    public boolean canWrite(String module,String field){return lookup(writable,module,Collections.emptyMap()).getOrDefault(field,true);}
    public boolean hasHiddenFields(String module){return lookup(readable,module,Collections.emptyMap()).containsValue(false);}
    private static ApiException invalid(){return new ApiException(503,"ACCESS_CONFIGURATION_INVALID","The current access configuration could not be validated.");}
}
