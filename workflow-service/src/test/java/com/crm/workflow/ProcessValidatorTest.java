package com.crm.workflow;
import com.crm.workflow.process.ProcessValidator;
import com.crm.workflow.service.CriteriaEvaluator;
import com.crm.common.api.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ProcessValidatorTest {
 private final ObjectMapper mapper=new ObjectMapper();private final ProcessValidator validator=new ProcessValidator(mapper,new CriteriaEvaluator(mapper));
 @Test void acceptsBoundedTypedCadenceAndApproval(){assertDoesNotThrow(()->validator.validate("CADENCE","leads","{\"steps\":[{\"key\":\"followup\",\"delaySeconds\":3600,\"condition\":{\"field\":\"record.status\",\"operator\":\"EQ\",\"value\":\"NEW\"},\"action\":{\"type\":\"SEND_EMAIL\",\"params\":{\"to\":\"{{record.email}}\",\"subject\":\"Hello {{firstName}}\",\"body\":\"Thank you\"}}}]}"));assertDoesNotThrow(()->validator.validate("APPROVAL","deals","{\"stages\":[{\"key\":\"manager\",\"approverUserIds\":[7,8],\"mode\":\"ALL\"}]}"));}
 @Test void rejectsExecutableAndUnsupportedActionsAndFields(){for(String action:new String[]{"UPDATE_RECORD","EVAL","CREATE_TASK"})assertThrows(ApiException.class,()->validator.validate("MACRO","leads","{\"steps\":[{\"key\":\"one\",\"action\":{\"type\":\""+action+"\",\"params\":{}}}]}"));assertThrows(ApiException.class,()->validator.validate("MACRO","leads","{\"steps\":[{\"key\":\"one\",\"action\":{\"type\":\"SEND_EMAIL\",\"params\":{\"to\":\"{{password}}\",\"subject\":\"Hello\",\"body\":\"Hi\"}}}]}"));}
 @Test void rejectsUnreachableBlueprintAndInvalidApprovers(){assertThrows(ApiException.class,()->validator.validate("BLUEPRINT","leads","{\"states\":[\"New\",\"Done\",\"Invisible\"],\"initialState\":\"New\",\"transitions\":[{\"key\":\"complete\",\"from\":\"New\",\"to\":\"Done\"}]}"));assertThrows(ApiException.class,()->validator.validate("APPROVAL","deals","{\"stages\":[{\"key\":\"manager\",\"approverUserIds\":[7,7]}]}"));}
 @Test void macroCannotHideDelaysAndMalformedConditionsFailClosed(){assertThrows(ApiException.class,()->validator.validate("MACRO","leads","{\"steps\":[{\"key\":\"one\",\"delaySeconds\":1,\"action\":{\"type\":\"SEND_NOTIFICATION\",\"params\":{\"recipientUserId\":7}}}]}"));assertThrows(ApiException.class,()->validator.validate("CADENCE","leads","{\"steps\":[{\"key\":\"one\",\"condition\":{\"operator\":\"OR\",\"conditions\":[]},\"action\":{\"type\":\"SEND_NOTIFICATION\",\"params\":{\"recipientUserId\":7}}}]}"));}
}
