package com.ltp.emailconsumerservice.repo;

import com.ltp.emailconsumerservice.entity.DispatchStatus;
import com.ltp.emailconsumerservice.entity.EmailDispatch;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmailDispatchRepository extends JpaRepository<EmailDispatch, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({
            @QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")
    })
    @Query("""
        SELECT d
        FROM EmailDispatch d
        WHERE d.campaignId = :campaignId
          AND d.email = :email
    """)
    Optional<EmailDispatch> lockByCampaignAndEmail(
            @Param("campaignId") String campaignId,
            @Param("email") String email
    );

    long countByCampaignId(String campaignId);

    long countByCampaignIdAndStatus(String campaignId, DispatchStatus status);
}