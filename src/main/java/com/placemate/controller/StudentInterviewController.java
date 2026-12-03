package com.placemate.controller;

import com.placemate.dto.request.StartInterviewRequest;
import com.placemate.dto.request.SubmitInterviewRequest;
import com.placemate.dto.response.InterviewResponse;
import com.placemate.dto.response.InterviewSummary;
import com.placemate.dto.response.PageResponse;
import com.placemate.security.AuthenticatedUser;
import com.placemate.service.InterviewService;
import com.placemate.service.JobService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Mock interviews of the logged-in student. */
@RestController
@RequestMapping("/api/student/interviews")
@PreAuthorize("hasRole('STUDENT')")
public class StudentInterviewController {

    private final InterviewService interviewService;

    public StudentInterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    /** Body is optional: {} starts a 5-question technical mix. */
    @PostMapping
    public ResponseEntity<InterviewResponse> start(@Valid @RequestBody(required = false) StartInterviewRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        StartInterviewRequest effective = request == null ? new StartInterviewRequest(null, null) : request;
        return ResponseEntity.status(HttpStatus.CREATED).body(interviewService.start(effective, user));
    }

    @GetMapping
    public PageResponse<InterviewSummary> history(@AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return interviewService.history(user, JobService.pageable(page, size));
    }

    @GetMapping("/{id}")
    public InterviewResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return interviewService.get(id, user);
    }

    @PostMapping("/{id}/submit")
    public InterviewResponse submit(@PathVariable Long id, @Valid @RequestBody SubmitInterviewRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return interviewService.submit(id, request, user);
    }
}
