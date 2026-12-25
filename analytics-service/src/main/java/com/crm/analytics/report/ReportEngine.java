package com.crm.analytics.report;
import com.crm.common.api.ApiException;
import org.springframework.stereotype.Component;
import java.math.*;
import java.time.*;
import java.util.*;
@Component
public class ReportEngine {
 public Map<String,Object> run(ReportDefinition d,List<Map<String,Object>> source){
  List<Map<String,Object>> columns=new ArrayList<>(),rows=new ArrayList<>();
  if(d.operation==null){for(String f:d.fields)columns.add(column(f));for(Map<String,Object> record:source){Map<String,Object> row=new LinkedHashMap<>();for(String f:d.fields)row.put(f,record.get(f));rows.add(row);}}
  else {
   if(d.monetary()&&!d.groupBy.contains("currency")){Set<String> currencies=new HashSet<>();for(Map<String,Object> row:source)currencies.add(String.valueOf(row.getOrDefault("currency","UNSPECIFIED")));if(currencies.size()>1)throw new ApiException(422,"MIXED_CURRENCIES","Group by currency or filter to one currency before totaling monetary values.");}
   for(String f:d.groupBy)columns.add(column(f));String key=d.aggregateKey();columns.add(column(key));
   Map<List<Object>,Accumulator> grouped=new LinkedHashMap<>();if(source.isEmpty()&&d.groupBy.isEmpty())grouped.put(Collections.emptyList(),new Accumulator());
   for(Map<String,Object> record:source){List<Object> group=new ArrayList<>();for(String f:d.groupBy)group.add(groupValue(f,record,d.timezone));Accumulator a=grouped.computeIfAbsent(group,g->new Accumulator());Object value=d.aggregateField==null||d.aggregateField.isEmpty()?null:record.get(d.aggregateField);a.add(value,d.operation,d.aggregateField==null||d.aggregateField.isEmpty());}
   for(Map.Entry<List<Object>,Accumulator> e:grouped.entrySet()){Map<String,Object> row=new LinkedHashMap<>();for(int i=0;i<d.groupBy.size();i++)row.put(d.groupBy.get(i),e.getKey().get(i));row.put(key,e.getValue().value(d.operation));rows.add(row);}
  }
  Map<String,Object> result=new LinkedHashMap<>();result.put("columns",columns);result.put("rows",rows);result.put("totalRows",rows.size());result.put("sourceRecordCount",source.size());result.put("timezone",d.timezone.getId());result.put("generatedAt",Instant.now().toString());return result;
 }
 private Map<String,Object> column(String key){Map<String,Object> c=new LinkedHashMap<>();c.put("key",key);c.put("label",key.replace('_',' '));return c;}
 private Object groupValue(String key,Map<String,Object> row,ZoneId zone){String[] parts=key.split(":");Object value=row.get(parts[0]);if(parts.length==1||value==null)return value;ZonedDateTime date=parseInstant(value).atZone(zone);return parts[1].equals("year")?String.valueOf(date.getYear()):parts[1].equals("month")?YearMonth.from(date).toString():date.toLocalDate().toString();}
 public static Instant parseInstant(Object value){
  try{if(value instanceof List){List<?> l=(List<?>)value;return LocalDateTime.of(((Number)l.get(0)).intValue(),((Number)l.get(1)).intValue(),((Number)l.get(2)).intValue(),l.size()>3?((Number)l.get(3)).intValue():0,l.size()>4?((Number)l.get(4)).intValue():0,l.size()>5?((Number)l.get(5)).intValue():0).toInstant(ZoneOffset.UTC);}String text=value.toString();try{return Instant.parse(text);}catch(java.time.format.DateTimeParseException ignored){}try{return OffsetDateTime.parse(text).toInstant();}catch(java.time.format.DateTimeParseException ignored){}return text.length()==10?LocalDate.parse(text).atStartOfDay().toInstant(ZoneOffset.UTC):LocalDateTime.parse(text).toInstant(ZoneOffset.UTC);}catch(RuntimeException e){throw new ApiException(422,"INVALID_SOURCE_DATE","A source record contains an invalid date.");}
 }
 private static class Accumulator {
  long count;BigDecimal sum=BigDecimal.ZERO,min,max;
  void add(Object value,String op,boolean countAll){if(op.equals("COUNT")){if(countAll||value!=null)count++;return;}if(value==null)return;BigDecimal number;try{number=new BigDecimal(value.toString());}catch(NumberFormatException e){throw new ApiException(422,"INVALID_SOURCE_NUMBER","A source record contains a non-numeric aggregate value.");}count++;sum=sum.add(number);min=min==null||number.compareTo(min)<0?number:min;max=max==null||number.compareTo(max)>0?number:max;}
  Object value(String op){switch(op){case "COUNT":return count;case "SUM":return sum;case "AVG":return count==0?null:sum.divide(BigDecimal.valueOf(count),8,RoundingMode.HALF_UP).stripTrailingZeros();case "MIN":return min;default:return max;}}
 }
 public String csv(Map<String,Object> result){
  List<?> columns=(List<?>)result.get("columns"),rows=(List<?>)result.get("rows");StringBuilder out=new StringBuilder();List<String> keys=new ArrayList<>();for(Object c:columns)keys.add(String.valueOf(((Map<?,?>)c).get("key")));appendCsv(out,keys);for(Object r:rows){List<String> values=new ArrayList<>();for(String key:keys){Object value=((Map<?,?>)r).get(key);values.add(value==null?"":value.toString());}appendCsv(out,values);}return out.toString();
 }
 private void appendCsv(StringBuilder out,List<String> values){for(int i=0;i<values.size();i++){if(i>0)out.append(',');String value=values.get(i);String trimmed=value.trim();if(!trimmed.isEmpty()&&"=+-@\t\r".indexOf(trimmed.charAt(0))>=0)value="'"+value;out.append('"').append(value.replace("\"","\"\"")).append('"');}out.append("\r\n");}
}
