package com.ltp.emailproducerservice.repo;

import com.ltp.emailproducerservice.entity.ExcelUploadRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ExcelUploadRecordRepository extends JpaRepository<ExcelUploadRecord, Long> {
}
