package com.smartinventory.repository;

import com.smartinventory.entity.ApplicationLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationLogRepository extends JpaRepository<ApplicationLog, Integer> {
}
