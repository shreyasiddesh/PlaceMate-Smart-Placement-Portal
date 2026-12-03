package com.placemate.service;

import com.placemate.dto.request.JobRequest;
import com.placemate.dto.response.JobResponse;
import com.placemate.dto.response.PageResponse;
import com.placemate.entity.Company;
import com.placemate.entity.Job;
import com.placemate.entity.Recruiter;
import com.placemate.entity.enums.JobStatus;
import com.placemate.entity.enums.UserRole;
import com.placemate.exception.BadRequestException;
import com.placemate.exception.ResourceNotFoundException;
import com.placemate.repository.CompanyRepository;
import com.placemate.repository.JobRepository;
import com.placemate.repository.RecruiterRepository;
import com.placemate.repository.UserRepository;
import com.placemate.security.AuthenticatedUser;
import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Job postings. Rules:
 *  - a RECRUITER may only create/edit jobs if an admin approved them, and only their OWN jobs;
 *  - an ADMIN may create jobs for any company (companyId required) and edit any job;
 *  - a STUDENT only ever sees OPEN jobs.
 */
@Service
public class JobService {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    private final JobRepository jobRepository;
    private final CompanyRepository companyRepository;
    private final RecruiterRepository recruiterRepository;
    private final UserRepository userRepository;

    public JobService(JobRepository jobRepository, CompanyRepository companyRepository,
            RecruiterRepository recruiterRepository, UserRepository userRepository) {
        this.jobRepository = jobRepository;
        this.companyRepository = companyRepository;
        this.recruiterRepository = recruiterRepository;
        this.userRepository = userRepository;
    }

    /** Newest first; page size is capped so a client cannot ask for everything at once. */
    public static Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Transactional
    public JobResponse create(JobRequest request, AuthenticatedUser actor) {
        Job job = new Job();
        job.setCompany(resolveCompany(request, actor));
        job.setPostedBy(userRepository.getReferenceById(actor.getId()));
        apply(job, request);
        jobRepository.saveAndFlush(job);
        log.info("Job created (id={}, by user id={})", job.getId(), actor.getId());
        return toResponse(job);
    }

    @Transactional
    public JobResponse update(Long id, JobRequest request, AuthenticatedUser actor) {
        Job job = loadManageable(id, actor);
        apply(job, request);
        jobRepository.saveAndFlush(job);
        log.info("Job updated (id={}, by user id={})", id, actor.getId());
        return toResponse(job);
    }

    /** Open jobs for everyone logged in; optional title search. */
    @Transactional(readOnly = true)
    public PageResponse<JobResponse> listOpen(String query, Pageable pageable) {
        Page<Job> page = query == null || query.isBlank()
                ? jobRepository.findByStatus(JobStatus.OPEN, pageable)
                : jobRepository.findByStatusAndTitleContainingIgnoreCase(JobStatus.OPEN, query.trim(), pageable);
        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public PageResponse<JobResponse> listOwn(AuthenticatedUser actor, Pageable pageable) {
        return PageResponse.from(jobRepository.findByPostedById(actor.getId(), pageable).map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public PageResponse<JobResponse> listAll(Pageable pageable) {
        return PageResponse.from(jobRepository.findAll(pageable).map(this::toResponse));
    }

    /** All companies by name, for the admin's job form. */
    @Transactional(readOnly = true)
    public java.util.List<com.placemate.dto.response.CompanyResponse> listCompanies() {
        return companyRepository.findAll(Sort.by("name")).stream()
                .map(c -> new com.placemate.dto.response.CompanyResponse(c.getId(), c.getName(), c.isVerified())).toList();
    }

    /** Students get a 404 for closed jobs; staff can see everything. */
    @Transactional(readOnly = true)
    public JobResponse getVisible(Long id, AuthenticatedUser actor) {
        Job job = jobRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Job not found"));
        if (actor.getRole() == UserRole.STUDENT && job.getStatus() != JobStatus.OPEN) {
            throw new ResourceNotFoundException("Job not found");
        }
        return toResponse(job);
    }

    /** A job the actor is allowed to change. Other recruiters' jobs look like "not found". */
    @Transactional(readOnly = true)
    public Job loadManageable(Long id, AuthenticatedUser actor) {
        Job job = jobRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Job not found"));
        if (actor.getRole() == UserRole.ADMIN) {
            return job;
        }
        if (actor.getRole() != UserRole.RECRUITER || !job.getPostedBy().getId().equals(actor.getId())) {
            throw new ResourceNotFoundException("Job not found");
        }
        requireApproved(actor);
        return job;
    }

    // ------------------------------------------------------------------ helpers

    private Company resolveCompany(JobRequest request, AuthenticatedUser actor) {
        if (actor.getRole() == UserRole.ADMIN) {
            if (request.companyId() == null) {
                throw new BadRequestException("companyId is required when an admin creates a job");
            }
            return companyRepository.findById(request.companyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        }
        return requireApproved(actor).getCompany();
    }

    /** Defence in depth: the controller already demands an approved recruiter, the service checks again. */
    private Recruiter requireApproved(AuthenticatedUser actor) {
        Recruiter recruiter = recruiterRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new AccessDeniedException("No recruiter profile"));
        if (!recruiter.isApproved()) {
            throw new AccessDeniedException("Recruiter is not approved");
        }
        return recruiter;
    }

    private static void apply(Job job, JobRequest request) {
        if (request.salaryMin() != null && request.salaryMax() != null && request.salaryMax().compareTo(request.salaryMin()) < 0) {
            throw new BadRequestException("salaryMax must not be less than salaryMin");
        }
        job.setTitle(request.title().trim());
        job.setDescription(request.description().trim());
        job.setLocation(blankToNull(request.location()));
        job.setJobType(request.jobType());
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        job.setMinCgpa(request.minCgpa() == null ? BigDecimal.ZERO : request.minCgpa());
        job.setEligibleBranches(blankToNull(request.eligibleBranches()));
        job.setDeadline(request.deadline());
        job.setStatus(request.status() == null ? JobStatus.OPEN : request.status());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    JobResponse toResponse(Job job) {
        return new JobResponse(job.getId(), job.getTitle(), job.getDescription(), job.getLocation(), job.getJobType(),
                job.getSalaryMin(), job.getSalaryMax(), job.getMinCgpa(), job.getEligibleBranches(), job.getDeadline(),
                job.getStatus(), job.getCompany().getId(), job.getCompany().getName(), job.getCreatedAt());
    }
}
