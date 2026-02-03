package com.ltp.emailconsumerservice.repo;

import com.ltp.emailconsumerservice.entity.FailedEmail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FailedEmailRepository
        extends JpaRepository<FailedEmail, Long> {
}