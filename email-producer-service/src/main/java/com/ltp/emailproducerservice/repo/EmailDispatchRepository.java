package com.ltp.emailproducerservice.repo;

import com.ltp.emailproducerservice.entity.DispatchStatus;
import com.ltp.emailproducerservice.entity.EmailDispatch;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmailDispatchRepository extends JpaRepository<EmailDispatch, Long> {

    Optional<EmailDispatch> findByCampaignIdAndEmail(String campaignId, String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM EmailDispatch d WHERE d.campaignId = :campaignId AND d.status = :status")
    List<EmailDispatch> lockNextBatch(
            @Param("campaignId") String campaignId,
            @Param("status") DispatchStatus status,
            Pageable pageable
    );
}
