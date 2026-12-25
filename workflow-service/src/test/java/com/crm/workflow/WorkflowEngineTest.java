package com.crm.workflow;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.workflow.dto.WorkflowTriggerDTO;
import com.crm.workflow.entity.*;
import com.crm.workflow.repository.*;
import com.crm.workflow.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class WorkflowEngineTest {
    private WorkflowRuleRepository rules;private WorkflowLogRepository logs;private WorkflowEventRepository events;private WorkflowEngine engine;private ActorContext.Scope scope;
    @BeforeEach void setup(){rules=mock(WorkflowRuleRepository.class);logs=mock(WorkflowLogRepository.class);events=mock(WorkflowEventRepository.class);when(events.findByCompanyIdAndEventId(anyString(),anyString())).thenReturn(Optional.empty());ObjectMapper mapper=new ObjectMapper();engine=new WorkflowEngine(rules,logs,mock(WorkflowActionRepository.class),events,new CriteriaEvaluator(mapper),mapper);scope=ActorContext.with(new Actor(7,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"test"));when(logs.save(any())).thenAnswer(i->i.getArgument(0));}
    @AfterEach void close(){scope.close();}
    private WorkflowRule rule(){WorkflowRule r=new WorkflowRule();r.setId(3L);r.setName("Qualified lead");r.setCompanyId("company-a");r.setEntityType("LEAD");r.setTriggerEvent("CREATED");r.setActionType("SEND_NOTIFICATION");r.setConditionExpression("{\"field\":\"score\",\"operator\":\"GTE\",\"value\":80}");return r;}
    private WorkflowTriggerDTO event(){WorkflowTriggerDTO e=new WorkflowTriggerDTO();e.setCompanyId("company-a");e.setEntityType("LEAD");e.setEntityId(12L);e.setTriggerEvent("CREATED");e.setEventId("evt-001");e.setData(Collections.singletonMap("score",90));return e;}
    private void matching(WorkflowRule r){when(rules.findByCompanyIdAndEntityTypeAndTriggerEventAndActiveTrueAndIsDeletedFalseOrderByPriorityDesc("company-a","LEAD","CREATED")).thenReturn(Collections.singletonList(r));when(logs.findByCompanyIdAndEventIdAndRuleId(anyString(),anyString(),anyLong())).thenReturn(Optional.empty());}
    @Test void queuesPersistedExecutionWithCompanyAndDelay(){WorkflowRule r=rule();r.setDelaySeconds(300);matching(r);WorkflowLog log=engine.processEvent(event()).get(0);assertEquals(WorkflowLog.ExecutionStatus.PENDING,log.getStatus());assertEquals("company-a",log.getCompanyId());assertEquals("evt-001",log.getEventId());assertTrue(log.getAvailableAt().isAfter(LocalDateTime.now(java.time.ZoneOffset.UTC).plusMinutes(4)));assertEquals(7L,log.getInitiatedBy());}
    @Test void duplicateEventReturnsExistingExecution(){WorkflowRule r=rule();matching(r);WorkflowLog old=new WorkflowLog();old.setId(55L);when(logs.findByCompanyIdAndEventIdAndRuleId("company-a","evt-001",3L)).thenReturn(Optional.of(old));assertSame(old,engine.processEvent(event()).get(0));verify(logs,never()).save(any());}
    @Test void eventIdCannotBeReusedForDifferentPayload(){WorkflowEvent previous=new WorkflowEvent();previous.setPayloadHash("different");when(events.findByCompanyIdAndEventId("company-a","evt-001")).thenReturn(Optional.of(previous));assertEquals(409,assertThrows(ApiException.class,()->engine.processEvent(event())).getStatus());verifyNoInteractions(rules);}
    @Test void rejectsSpoofedCompanyBeforeQuery(){WorkflowTriggerDTO event=event();event.setCompanyId("company-b");assertEquals(403,assertThrows(ApiException.class,()->engine.processEvent(event)).getStatus());verifyNoInteractions(rules);}
    @Test void malformedLegacyCriteriaFailsClosed(){WorkflowRule r=rule();r.setConditionExpression("payload.score > 80");matching(r);assertEquals(WorkflowLog.ExecutionStatus.FAILED,engine.processEvent(event()).get(0).getStatus());}
    @Test void ordinaryUserCannotCreateRules(){try(ActorContext.Scope ignored=ActorContext.with(new Actor(9,"company-a",Collections.singleton("ROLE_USER"),Collections.emptySet(),"user"))){assertEquals(403,assertThrows(ApiException.class,()->engine.createRule(rule())).getStatus());}verify(rules,never()).save(any());}
    @Test void unsupportedActionRejectedBeforeSaving(){WorkflowRule r=rule();r.setActionType("RUN_ARBITRARY_SCRIPT");assertThrows(IllegalArgumentException.class,()->engine.createRule(r));verify(rules,never()).save(any());}
}
