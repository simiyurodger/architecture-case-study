package com.lending.data.repository.command;

import com.lending.data.entity.LoanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface LoanCommandRepository extends JpaRepository<LoanEntity, UUID> {
}
