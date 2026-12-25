package com.crm.common.api;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class JsonPayloadTest {
 private byte[] json(String value){return value.getBytes(StandardCharsets.UTF_8);}
 @Test void extremeNumericExponentsAreRejectedBeforeDecimalReserialization(){for(String number:new String[]{"1e2147483647","1e-2147483647","-1E+5000","0.1e-2000"})assertEquals(400,assertThrows(ApiException.class,()->JsonPayload.validate(json("{\"nested\":["+number+"]}"),1048576,64)).getStatus());}
 @Test void exponentLikeContentInsideRecordTextIsNotTreatedAsANumber(){assertDoesNotThrow(()->JsonPayload.validate(json("{\"description\":\"1e2147483647 and \\\"quoted\\\" numbers\",\"value\":-1.25e2}"),1048576,64));}
 @Test void ordinaryExactMoneyAndScientificNotationRemainAccepted(){assertDoesNotThrow(()->JsonPayload.validate(json("{\"value\":9007199254740991.12345678,\"items\":[1,0,-0.001,1.2E+5,true,null]}"),1048576,64));}
 @Test void numericExpansionHasAnAggregateBudget(){StringBuilder data=new StringBuilder("[");for(int i=0;i<50;i++){if(i>0)data.append(',');data.append("1e1000");}data.append(']');assertEquals(400,assertThrows(ApiException.class,()->JsonPayload.validate(json(data.toString()),1000,64)).getStatus());}
 @Test void oversizedAndOvernestedPayloadsFailWithoutParsing(){assertEquals(413,assertThrows(ApiException.class,()->JsonPayload.validate(json("{\"name\":\"Long\"}"),5,64)).getStatus());assertThrows(ApiException.class,()->JsonPayload.validate(json("[[[0]]]"),1000,2));}
 @Test void jsonEncodedInsideARecordStringHasTheSameBounds(){StringBuilder nested=new StringBuilder();for(int i=0;i<100;i++)nested.append('[');nested.append('0');for(int i=0;i<100;i++)nested.append(']');java.util.Map<String,Object> values=new java.util.LinkedHashMap<>();values.put("name","Guided fixture");values.put("questions",nested.toString());com.crm.common.records.store.RecordStore store=new com.crm.common.records.store.RecordStore(null,new com.fasterxml.jackson.databind.ObjectMapper());assertEquals(400,assertThrows(ApiException.class,()->store.validate("guided-selling",values)).getStatus());values.put("questions","[1e2147483647]");assertEquals(400,assertThrows(ApiException.class,()->store.validate("guided-selling",values)).getStatus());}
}
