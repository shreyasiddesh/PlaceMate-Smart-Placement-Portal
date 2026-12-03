package com.placemate.controller;

import com.placemate.dto.response.JobResponse;
import com.placemate.dto.response.PageResponse;
import com.placemate.security.AuthenticatedUser;
import com.placemate.service.JobService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only job listing for any logged-in user (students browse here). */
@RestController
@RequestMapping("/api/jobs")
@PreAuthorize("isAuthenticated()")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    /** GET /api/jobs?q=java&page=0&size=10 - open jobs, newest first. */
    @GetMapping
    public PageResponse<JobResponse> list(@RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return jobService.listOpen(q, JobService.pageable(page, size));
    }

    @GetMapping("/{id}")
    public JobResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return jobService.getVisible(id, user);
    }
}
