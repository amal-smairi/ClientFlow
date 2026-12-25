package com.crm.workflow;
import com.crm.workflow.service.CriteriaEvaluator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CriteriaEvaluatorTest {
    private final CriteriaEvaluator evaluator=new CriteriaEvaluator(new ObjectMapper());
    @Test void evaluatesTypedCompoundCriteria(){Map<String,Object> data=new HashMap<>();data.put("score",85);data.put("status","NEW");assertTrue(evaluator.matches("{\"operator\":\"AND\",\"conditions\":[{\"field\":\"score\",\"operator\":\"GTE\",\"type\":\"NUMBER\",\"value\":80},{\"field\":\"status\",\"operator\":\"EQ\",\"value\":\"NEW\"}]}",data));data.put("score",60);assertFalse(evaluator.matches("{\"field\":\"score\",\"operator\":\">=\",\"value\":80}",data));}
    @Test void rejectsMalformedOrExecutableExpression(){assertThrows(IllegalArgumentException.class,()->evaluator.validate("payload.status == 'NEW'"));assertThrows(IllegalArgumentException.class,()->evaluator.matches("{\"field\":\"score\",\"operator\":\"EVAL\",\"value\":80}",Collections.singletonMap("score",100)));}
    @Test void rejectsUnboundedOrEmptyGroups(){assertThrows(IllegalArgumentException.class,()->evaluator.validate("{\"operator\":\"OR\",\"conditions\":[]}"));String expression="{\"field\":\"score\",\"operator\":\"EQ\",\"value\":1}";for(int i=0;i<10;i++)expression="{\"operator\":\"AND\",\"conditions\":["+expression+"]}";String deep=expression;assertThrows(IllegalArgumentException.class,()->evaluator.validate(deep));}
    @Test void comparesIsoDatesAndNestedFields(){Map<String,Object> data=Collections.singletonMap("customer",Collections.singletonMap("lastContact","2026-11-24T10:00:00+05:30"));assertTrue(evaluator.matches("{\"field\":\"customer.lastContact\",\"operator\":\"GTE\",\"type\":\"DATE\",\"value\":\"2026-11-24T04:30:00Z\"}",data));}
    @Test void handlesMissingValuesWithoutAccidentalMatch(){assertFalse(evaluator.matches("{\"field\":\"score\",\"operator\":\"NE\",\"value\":0}",Collections.emptyMap()));assertTrue(evaluator.matches("{\"field\":\"score\",\"operator\":\"IS_EMPTY\"}",Collections.emptyMap()));}
    @Test void supportsMembershipAndExactDecimalComparison(){assertTrue(evaluator.matches("{\"field\":\"status\",\"operator\":\"IN\",\"value\":[\"NEW\",\"QUALIFIED\"]}",Collections.singletonMap("status","QUALIFIED")));assertTrue(evaluator.matches("{\"field\":\"value\",\"operator\":\"EQ\",\"type\":\"NUMBER\",\"value\":0.10}",Collections.singletonMap("value","0.100")));}
    @Test void compositeValuesCannotTurnIntoMatchAll(){assertThrows(IllegalArgumentException.class,()->evaluator.validate("{\"field\":\"status\",\"operator\":\"CONTAINS\",\"value\":{}}"));assertThrows(IllegalArgumentException.class,()->evaluator.validate("{\"field\":\"score\",\"operator\":\"IN\",\"type\":\"NUMBER\",\"value\":[1,\"bad\"]}"));}
    @Test void rejectsInvalidTypedValues(){assertThrows(IllegalArgumentException.class,()->evaluator.validate("{\"field\":\"score\",\"operator\":\"GT\",\"type\":\"NUMBER\",\"value\":\"hello\"}"));assertThrows(IllegalArgumentException.class,()->evaluator.validate("{\"field\":\"date\",\"operator\":\"GT\",\"type\":\"DATE\",\"value\":\"yesterday\"}"));}
}
