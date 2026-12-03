package com.placemate.service;

import com.placemate.dto.response.RecruiterResponse;
import com.placemate.entity.Recruiter;
import com.placemate.exception.ResourceNotFoundException;
import com.placemate.repository.RecruiterRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin decisions about recruiter accounts.
 *
 * Approve:  approved = true  and the login account is (re-)enabled.
 * Reject:   approved = false and the login account is DISABLED, so a rejected recruiter can no longer log in
 *           and disappears from the "pending" list. Approving again later reverses it.
 * (There is no separate REJECTED state in the schema; adding one would need a new migration.)
 */
@Service
public class RecruiterApprovalService {

    private static final Logger log = LoggerFactory.getLogger(RecruiterApprovalService.class);

    private final RecruiterRepository recruiterRepository;

    public RecruiterApprovalService(RecruiterRepository recruiterRepository) {
        this.recruiterRepository = recruiterRepository;
    }

    @Transactional(readOnly = true)
    public List<RecruiterResponse> listPending() {
        return recruiterRepository.findPendingApproval().stream().map(RecruiterApprovalService::toResponse).toList();
    }

    @Transactional
    public RecruiterResponse setApproval(Long recruiterId, boolean approved, Long adminUserId) {
        Recruiter recruiter = recruiterRepository.findById(recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter not found"));
        recruiter.setApproved(approved);
        recruiter.getUser().setEnabled(approved);
        recruiterRepository.save(recruiter);
        log.info("Admin (user id={}) {} recruiter id={}", adminUserId, approved ? "approved" : "rejected", recruiterId);
        return toResponse(recruiter);
    }

    private static RecruiterResponse toResponse(Recruiter recruiter) {
        return new RecruiterResponse(recruiter.getId(), recruiter.getFullName(), recruiter.getUser().getEmail(),
                recruiter.getPhone(), recruiter.getDesignation(), recruiter.getCompany().getName(),
                recruiter.isApproved(), recruiter.getUser().isEnabled(), recruiter.getCreatedAt());
    }
}
