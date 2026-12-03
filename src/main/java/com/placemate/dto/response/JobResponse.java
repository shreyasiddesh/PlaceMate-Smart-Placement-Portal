package com.placemate.dto.response;

import com.placemate.entity.enums.JobStatus;
import com.placemate.entity.enums.JobType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record JobResponse(
        Long id,
        String title,
        String description,
        String location,
        JobType jobType,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        BigDecimal minCgpa,
        String eligibleBranches,
        LocalDate deadline,
        JobStatus status,
        Long companyId,
        String companyName,
        LocalDateTime createdAt) {
}
