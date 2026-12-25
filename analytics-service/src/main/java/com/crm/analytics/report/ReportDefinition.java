package com.crm.analytics.report;

import com.crm.common.api.ApiException;
import com.crm.common.records.ModuleCatalog;
import com.crm.common.records.ModuleDefinition;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.ZoneId;
import java.util.*;

/** Validated declarative reporting contract. It never accepts SQL, code, or arbitrary routes. */
public final class ReportDefinition {
    public final String module, filter, operation, aggregateField;
    public final List<String> fields, groupBy;
    public final ZoneId timezone;
    private final Map<String,String> fieldTypes;
    private ReportDefinition(String module, String filter, String operation, String aggregateField,
            List<String> fields, List<String> groupBy, ZoneId timezone, Map<String,String> types) {
        this.module=module; this.filter=filter; this.operation=operation; this.aggregateField=aggregateField;
        this.fields=Collections.unmodifiableList(new ArrayList<>(fields));
        this.groupBy=Collections.unmodifiableList(new ArrayList<>(groupBy)); this.timezone=timezone;
        this.fieldTypes=Collections.unmodifiableMap(new LinkedHashMap<>(types));
    }
    public static ReportDefinition parse(String data,ObjectMapper mapper) {
        if(data==null||data.length()>32000)throw ApiException.invalid("A report definition of at most 32000 characters is required.");
        try {
            JsonNode n=mapper.readTree(data);
            if(n==null||!n.isObject())throw ApiException.invalid("A report definition must be an object.");
            Set<String> allowed=new HashSet<>(Arrays.asList("module","fields","filter","groupBy","aggregate","timezone"));
            n.fieldNames().forEachRemaining(k->{if(!allowed.contains(k))throw ApiException.invalid("Unsupported report setting: "+k);});
            String module=n.path("module").asText().toLowerCase(Locale.ROOT);
            if(module.equals("cases"))module="tickets";
            if(!Arrays.asList("leads","contacts","accounts","deals","campaigns","tickets","activities").contains(module))throw ApiException.invalid("Unsupported report module.");
            ModuleDefinition catalog=ModuleCatalog.get(module.equals("activities")?"tasks":module);
            Map<String,String> types=new LinkedHashMap<>();for(Map<String,Object> f:catalog.getFields())types.put(f.get("key").toString(),f.get("type").toString());
            types.put("id","number");types.put("createdAt","datetime");types.put("updatedAt","datetime");types.put("createdBy","user");
            if(module.equals("activities"))types.put("type","text");
            List<String> fields=strings(n.get("fields"),false);if(fields.isEmpty())fields.addAll(Arrays.asList("id",catalog.getFields().get(0).get("key").toString()));
            if(fields.size()>30)throw ApiException.invalid("Select at most 30 report fields.");for(String f:fields)requireField(types,f);
            List<String> groups=strings(n.get("groupBy"),true);if(groups.size()>2)throw ApiException.invalid("Use at most two grouping fields.");
            for(String g:groups){String[] parts=g.split(":",-1);requireField(types,parts[0]);if(parts.length>2||parts.length==2&&(!Arrays.asList("day","month","year").contains(parts[1])||!Arrays.asList("date","datetime").contains(types.get(parts[0]))))throw ApiException.invalid("Date grouping supports :day, :month, or :year.");}
            String op=null,aggregateField=null;JsonNode aggregate=n.get("aggregate");
            if(aggregate!=null&&!aggregate.isNull()){
                if(!aggregate.isObject())throw ApiException.invalid("Aggregate must be an object.");
                op=aggregate.path("operation").asText().toUpperCase(Locale.ROOT);aggregateField=aggregate.path("field").asText("");
                if(!Arrays.asList("COUNT","SUM","AVG","MIN","MAX").contains(op))throw ApiException.invalid("Unsupported aggregate operation.");
                if(!aggregateField.isEmpty())requireField(types,aggregateField);
                if(!op.equals("COUNT")&&(aggregateField.isEmpty()||!Arrays.asList("number","currency").contains(types.get(aggregateField))))throw ApiException.invalid("Numeric aggregation requires a numeric or currency field.");
            }
            if(op==null&&!groups.isEmpty())throw ApiException.invalid("Grouping requires an aggregate.");
            JsonNode filter=n.get("filter");String encoded=null;if(filter!=null&&!filter.isNull()){validateFilter(filter,types,0,new int[]{0});encoded=mapper.writeValueAsString(filter);}
            ZoneId zone;try{zone=ZoneId.of(n.path("timezone").asText("UTC"));}catch(java.time.DateTimeException e){throw ApiException.invalid("Unknown report timezone.");}
            return new ReportDefinition(module,encoded,op,aggregateField,fields,groups,zone,types);
        }catch(java.io.IOException e){throw ApiException.invalid("Report definition must be valid JSON.");}
    }
    public void requireReadable(com.crm.common.security.Actor actor,ObjectMapper mapper){
        Set<String> used=new HashSet<>(fields);for(String group:groupBy)used.add(group.split(":")[0]);if(aggregateField!=null&&!aggregateField.isEmpty())used.add(aggregateField);
        if(filter!=null)try{collectFilterFields(mapper.readTree(filter),used);}catch(java.io.IOException e){throw new IllegalStateException("Stored validated filter could not be read",e);}
        String key=module.equals("tickets")?"cases":module;
        for(String field:used){if(!actor.canReadField(key,field))throw ApiException.forbidden();if(module.equals("activities"))for(String activity:Arrays.asList("tasks","meetings","calls"))if(!actor.canReadField(activity,field))throw ApiException.forbidden();}
    }
    private void collectFilterFields(JsonNode node,Set<String> fields){if(node.has("field"))fields.add(node.path("field").asText());if(node.has("conditions"))for(JsonNode child:node.get("conditions"))collectFilterFields(child,fields);}
    public boolean monetary(){return aggregateField!=null&&"currency".equals(fieldTypes.get(aggregateField));}
    public String aggregateKey(){return operation.equals("COUNT")?"count":operation.toLowerCase(Locale.ROOT)+"_"+aggregateField;}
    private static void requireField(Map<String,String> types,String field){if(!types.containsKey(field))throw ApiException.invalid("Unsupported report field: "+field);}
    private static List<String> strings(JsonNode n,boolean scalar){List<String> out=new ArrayList<>();if(n==null||n.isNull())return out;if(scalar&&n.isTextual()){out.add(n.asText());return out;}if(!n.isArray())throw ApiException.invalid("Fields and groups must be arrays.");for(JsonNode v:n){if(!v.isTextual()||out.contains(v.asText()))throw ApiException.invalid("Report fields must be distinct names.");out.add(v.asText());}return out;}
    private static void validateFilter(JsonNode n,Map<String,String> types,int depth,int[] count){
        if(n==null||!n.isObject()||depth>8||++count[0]>100)throw ApiException.invalid("Invalid or overly complex report filter.");
        String op=n.path("operator").asText(n.path("logic").asText("")).toUpperCase(Locale.ROOT);
        if(op.equals("AND")||op.equals("OR")){JsonNode children=n.get("conditions");if(children==null||!children.isArray()||children.size()==0)throw ApiException.invalid("Filter groups must contain conditions.");for(JsonNode c:children)validateFilter(c,types,depth+1,count);return;}
        requireField(types,n.path("field").asText());
        if(!Arrays.asList("EQ","NE","GT","GTE","LT","LTE","CONTAINS","STARTS_WITH","ENDS_WITH","IS_EMPTY","IS_NOT_EMPTY").contains(op))throw ApiException.invalid("Unsupported report filter operator.");
        if(!op.equals("IS_EMPTY")&&!op.equals("IS_NOT_EMPTY")){JsonNode value=n.get("value");if(value==null||value.isNull()||value.isContainerNode())throw ApiException.invalid("Filter comparison requires a scalar value.");}
    }
}
