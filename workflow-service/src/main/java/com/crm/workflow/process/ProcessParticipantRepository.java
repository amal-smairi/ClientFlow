package com.crm.workflow.process;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ProcessParticipantRepository extends JpaRepository<ProcessParticipant,Long> {boolean existsByInstanceIdAndUserId(Long instanceId,Long userId);}
