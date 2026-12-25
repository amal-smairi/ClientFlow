package com.crm.analytics;
import com.crm.analytics.report.*;
import com.crm.common.api.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ReportEngineTest {
 private static Map<String,Object> map(Object... entries){Map<String,Object> map=new LinkedHashMap<>();for(int i=0;i<entries.length;i+=2)map.put(entries[i].toString(),entries[i+1]);return map;}
 private static Set<String> set(String... values){return new HashSet<>(Arrays.asList(values));}

 private final ObjectMapper mapper=new ObjectMapper();private final ReportEngine engine=new ReportEngine();
 private ReportDefinition definition(String json){return ReportDefinition.parse(json,mapper);}
 @SuppressWarnings("unchecked") private List<Map<String,Object>> rows(Map<String,Object> result){return (List<Map<String,Object>>)result.get("rows");}
 @Test void exactTotalsKeepYearsAndCurrenciesSeparate(){ReportDefinition d=definition("{\"module\":\"deals\",\"groupBy\":[\"createdAt:month\",\"currency\"],\"aggregate\":{\"operation\":\"SUM\",\"field\":\"value\"}}");List<Map<String,Object>> records=Arrays.asList(map("createdAt","2025-11-01T00:00:00Z","currency","INR","value","0.10"),map("createdAt","2026-11-01T00:00:00Z","currency","INR","value","0.20"),map("createdAt","2026-11-01T00:00:00Z","currency","USD","value","100"));List<Map<String,Object>> r=rows(engine.run(d,records));assertEquals(3,r.size());assertEquals("2025-11",r.get(0).get("createdAt:month"));assertEquals(new BigDecimal("0.20"),r.get(1).get("sum_value"));assertEquals("USD",r.get(2).get("currency"));}
 @Test void rejectsMonetaryTotalsAcrossCurrencies(){ReportDefinition d=definition("{\"module\":\"deals\",\"aggregate\":{\"operation\":\"SUM\",\"field\":\"value\"}}");ApiException e=assertThrows(ApiException.class,()->engine.run(d,Arrays.asList(map("currency","INR","value",1),map("currency","USD","value",1))));assertEquals("MIXED_CURRENCIES",e.getCode());}
 @Test void dateGroupsRespectTimezoneAtYearBoundary(){ReportDefinition d=definition("{\"module\":\"leads\",\"timezone\":\"Asia/Kolkata\",\"groupBy\":[\"createdAt:year\"],\"aggregate\":{\"operation\":\"COUNT\"}}");assertEquals("2027",rows(engine.run(d,Collections.singletonList(map("createdAt","2026-12-31T20:00:00Z")))).get(0).get("createdAt:year"));}
 @Test void nullValuesDoNotInflateAverageOrCount(){ReportDefinition d=definition("{\"module\":\"deals\",\"aggregate\":{\"operation\":\"AVG\",\"field\":\"value\"}}");List<Map<String,Object>> source=Arrays.asList(map("value","0.10"),map("value","0.20"),Collections.emptyMap());assertEquals(new BigDecimal("0.15"),rows(engine.run(d,source)).get(0).get("avg_value"));}
 @Test void emptyCountIsZeroAndEmptyAverageIsUnknown(){assertEquals(0L,rows(engine.run(definition("{\"module\":\"leads\",\"aggregate\":{\"operation\":\"COUNT\"}}"),Collections.emptyList())).get(0).get("count"));assertNull(rows(engine.run(definition("{\"module\":\"deals\",\"aggregate\":{\"operation\":\"AVG\",\"field\":\"value\"}}"),Collections.emptyList())).get(0).get("avg_value"));}
 @Test void rejectsExecutableOrMalformedDefinitions(){for(String json:Arrays.asList("{\"module\":\"users\"}","{\"module\":\"deals\",\"fields\":[\"password\"]}","{\"module\":\"deals\",\"aggregate\":{\"operation\":\"EVAL\",\"field\":\"value\"}}","{\"module\":\"leads\",\"filter\":{\"operator\":\"OR\",\"conditions\":[]}}","{\"module\":\"deals\",\"query\":\"select * from users\"}"))assertThrows(ApiException.class,()->definition(json));}
 @Test void csvQuotesEscapesAndPreventsSpreadsheetFormulas(){ReportDefinition d=definition("{\"module\":\"leads\",\"fields\":[\"firstName\",\"lastName\"]}");String csv=engine.csv(engine.run(d,Collections.singletonList(map("firstName","=IMPORTDATA(\"secret\")","lastName","Williams, Sr.\nJr."))));assertTrue(csv.contains("\"'=IMPORTDATA(\"\"secret\"\")\""));assertTrue(csv.contains("\"Williams, Sr.\nJr.\""));}
 @Test void hiddenFieldsCannotLeakThroughAggregateGroupsOrFilters(){Map<String,Object> valueRule=map("read",false,"write",false);Map<String,Object> access=map("fieldPermissions",map("deals",map("value",valueRule)));com.crm.common.security.Actor actor=new com.crm.common.security.Actor(7,"a",set("ROLE_USER"),set("READ_DEALS","VIEW_ANALYTICS"),null,null,new com.crm.common.security.AccessContext(access));for(String json:Arrays.asList("{\"module\":\"deals\",\"fields\":[\"value\"]}","{\"module\":\"deals\",\"aggregate\":{\"operation\":\"SUM\",\"field\":\"value\"}}","{\"module\":\"deals\",\"fields\":[\"id\"],\"filter\":{\"field\":\"value\",\"operator\":\"GTE\",\"value\":100}}"))assertEquals(403,assertThrows(ApiException.class,()->definition(json).requireReadable(actor,mapper)).getStatus());}

}
