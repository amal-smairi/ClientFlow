package com.crm.support;
import com.crm.support.client.*;
import com.crm.support.service.SupportReferenceVerifier;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class SupportReferenceVerifierTest {
 @Test void contactAndOwnerMustBelongToTheTrustedOrganization(){SupportRecordClient records=mock(SupportRecordClient.class);SupportDirectoryClient directory=mock(SupportDirectoryClient.class);SupportReferenceVerifier verifier=new SupportReferenceVerifier(records,directory);try(ActorContext.Scope ignored=ActorContext.with(new Actor(1,"a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),null))){when(records.contact(9)).thenReturn(Collections.singletonMap("companyId","b"));assertThrows(ApiException.class,()->verifier.contact(9L));Map<String,Object> otherUser=new HashMap<>();otherUser.put("id",2L);otherUser.put("enabled",true);otherUser.put("companyId","b");when(directory.users("a")).thenReturn(Collections.singletonList(otherUser));assertThrows(ApiException.class,()->verifier.owner(2L));otherUser.put("companyId","a");assertDoesNotThrow(()->verifier.owner(2L));}}
 @Test void ordinaryUsersCannotReassignEvenWhenDirectoryWouldContainUser(){SupportRecordClient records=mock(SupportRecordClient.class);SupportDirectoryClient directory=mock(SupportDirectoryClient.class);SupportReferenceVerifier verifier=new SupportReferenceVerifier(records,directory);try(ActorContext.Scope ignored=ActorContext.with(new Actor(1,"a",Collections.singleton("ROLE_USER"),Collections.emptySet(),null))){assertThrows(ApiException.class,()->verifier.owner(2L));verifier.owner(1L);verifyNoInteractions(directory);}}
}
