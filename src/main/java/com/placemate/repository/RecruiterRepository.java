package com.placemate.repository;

import com.placemate.entity.Recruiter;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RecruiterRepository extends JpaRepository<Recruiter, Long> {

    Optional<Recruiter> findByUserId(Long userId);

    List<Recruiter> findByCompanyId(Long companyId);

    /** Used by admins to list recruiters waiting for approval (approved = false). */
    List<Recruiter> findByApproved(boolean approved);

    /**
     * Recruiters that are still waiting for an admin decision: not approved AND the account is still enabled
     * (a rejected recruiter's account is disabled, so rejected ones are not listed). "join fetch" loads the user
     * and company in the same SQL query, avoiding one extra query per row (the N+1 problem).
     */
    @Query("select r from Recruiter r join fetch r.user u join fetch r.company "
            + "where r.approved = false and u.enabled = true order by r.createdAt asc")
    List<Recruiter> findPendingApproval();
}
