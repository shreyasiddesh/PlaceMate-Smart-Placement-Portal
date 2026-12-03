package com.placemate.dto.request;

import com.placemate.entity.enums.JobStatus;
import com.placemate.entity.enums.JobType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Body for creating/updating a job. companyId is only used when an ADMIN creates a job
 * (a recruiter's company always comes from their own profile and this field is ignored).
 */
public record JobRequest(
        @NotBlank @Size(max = 150) String title,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 150) String location,
        @NotNull JobType jobType,
        @DecimalMin("0.0") @Digits(integer = 10, fraction = 2) BigDecimal salaryMin,
        @DecimalMin("0.0") @Digits(integer = 10, fraction = 2) BigDecimal salaryMax,
        @DecimalMin("0.0") @DecimalMax("10.0") @Digits(integer = 2, fraction = 2) BigDecimal minCgpa,
        @Size(max = 255) String eligibleBranches,
        @FutureOrPresent LocalDate deadline,
        JobStatus status,
        Long companyId) {
}
