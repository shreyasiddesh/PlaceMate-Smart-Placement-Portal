package com.placemate.controller;

import com.placemate.dto.request.JobRequest;
import com.placemate.dto.request.StatusUpdateRequest;
import com.placemate.dto.response.ApplicationResponse;
import com.placemate.dto.response.JobResponse;
import com.placemate.dto.response.PageResponse;
import com.placemate.security.AuthenticatedUser;
import com.placemate.security.RequiresApprovedRecruiter;
import com.placemate.service.ApplicationService;
import com.placemate.service.JobService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Job management for recruiters. @RequiresApprovedRecruiter on the class means EVERY method here needs a
 * recruiter that an admin has approved (unapproved recruiters get 403).
 */
@RestController
@RequestMapping("/api/recruiter")
@RequiresApprovedRecruiter
public class RecruiterJobController {

    private final JobService jobService;
    private final ApplicationService applicationService;

    public RecruiterJobController(JobService jobService, ApplicationService applicationService) {
        this.jobService = jobService;
        this.applicationService = applicationService;
    }

    @PostMapping("/jobs")
    public ResponseEntity<JobResponse> create(@Valid @RequestBody JobRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobService.create(request, user));
    }

    @PutMapping("/jobs/{id}")
    public JobResponse update(@PathVariable Long id, @Valid @RequestBody JobRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return jobService.update(id, request, user);
    }

    /** The recruiter's own jobs (open and closed). */
    @GetMapping("/jobs")
    public PageResponse<JobResponse> myJobs(@AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return jobService.listOwn(user, JobService.pageable(page, size));
    }

    @GetMapping("/jobs/{id}/applications")
    public PageResponse<ApplicationResponse> applicants(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return applicationService.applicantsOf(id, user, JobService.pageable(page, size));
    }

    @PatchMapping("/applications/{id}/status")
    public ApplicationResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return applicationService.updateStatus(id, request, user);
    }
}
