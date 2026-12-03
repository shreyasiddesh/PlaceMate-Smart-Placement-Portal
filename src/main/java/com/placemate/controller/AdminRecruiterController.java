package com.placemate.controller;

import com.placemate.dto.request.ApprovalRequest;
import com.placemate.dto.response.RecruiterResponse;
import com.placemate.security.AuthenticatedUser;
import com.placemate.service.RecruiterApprovalService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only recruiter approval. Protected twice: the URL rule in SecurityConfig (/api/admin/** needs ADMIN)
 * and @PreAuthorize here (defence in depth).
 */
@RestController
@RequestMapping("/api/admin/recruiters")
@PreAuthorize("hasRole('ADMIN')")
public class AdminRecruiterController {

    private final RecruiterApprovalService approvalService;

    public AdminRecruiterController(RecruiterApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @GetMapping("/pending")
    public List<RecruiterResponse> pending() {
        return approvalService.listPending();
    }

    /** PATCH = partial update: only the approval state changes. */
    @PatchMapping("/{id}/approval")
    public RecruiterResponse setApproval(@PathVariable Long id, @Valid @RequestBody ApprovalRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return approvalService.setApproval(id, request.approved(), admin.getId());
    }
}
