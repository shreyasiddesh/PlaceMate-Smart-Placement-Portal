package com.placemate.service;

import com.placemate.dto.request.StatusUpdateRequest;
import com.placemate.dto.response.ApplicationResponse;
import com.placemate.dto.response.PageResponse;
import com.placemate.entity.Application;
import com.placemate.entity.Job;
import com.placemate.entity.Student;
import com.placemate.entity.enums.ApplicationStatus;
import com.placemate.entity.enums.JobStatus;
import com.placemate.exception.BadRequestException;
import com.placemate.exception.DuplicateResourceException;
import com.placemate.exception.ResourceNotFoundException;
import com.placemate.repository.ApplicationRepository;
import com.placemate.repository.JobRepository;
import com.placemate.repository.StudentRepository;
import com.placemate.repository.UserRepository;
import com.placemate.security.AuthenticatedUser;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Applying for jobs and reviewing applications. */
@Service
public class ApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationService.class);

    /** Statuses a recruiter/admin may set (APPLIED is the start state, WITHDRAWN belongs to the student). */
    private static final Set<ApplicationStatus> REVIEW_STATUSES = EnumSet.of(ApplicationStatus.UNDER_REVIEW,
            ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW_SCHEDULED, ApplicationStatus.SELECTED,
            ApplicationStatus.REJECTED);

    private final ApplicationRepository applicationRepository;
    private final JobRepository jobRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final JobService jobService;

    public ApplicationService(ApplicationRepository applicationRepository, JobRepository jobRepository,
            StudentRepository studentRepository, UserRepository userRepository, JobService jobService) {
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.jobService = jobService;
    }

    // ------------------------------------------------------------------ student

    /** Checks the job is open, the deadline, the CGPA and the branch, and rejects a second application. */
    @Transactional
    public ApplicationResponse apply(Long jobId, AuthenticatedUser actor) {
        Student student = studentOf(actor);
        Job job = jobRepository.findById(jobId).orElseThrow(() -> new ResourceNotFoundException("Job not found"));

        if (job.getStatus() != JobStatus.OPEN) {
            throw new BadRequestException("This job is closed");
        }
        if (job.getDeadline() != null && job.getDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("The application deadline has passed");
        }
        if (student.getCgpa().compareTo(job.getMinCgpa()) < 0) {
            throw new BadRequestException("Your CGPA is below the minimum required for this job (" + job.getMinCgpa() + ")");
        }
        if (!branchAllowed(job.getEligibleBranches(), student.getBranch())) {
            throw new BadRequestException("Your branch is not eligible for this job");
        }
        if (applicationRepository.existsByStudentIdAndJobId(student.getId(), job.getId())) {
            throw new DuplicateResourceException("You have already applied for this job");
        }

        try {
            Application application = new Application();
            application.setStudent(student);
            application.setJob(job);
            applicationRepository.saveAndFlush(application);
            log.info("Application created (id={}, job id={}, student id={})", application.getId(), job.getId(), student.getId());
            return toResponse(application);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("You have already applied for this job"); // two clicks at once
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> myApplications(AuthenticatedUser actor, Pageable pageable) {
        Student student = studentOf(actor);
        return PageResponse.from(applicationRepository.findByStudentId(student.getId(), pageable).map(this::toResponse));
    }

    // ------------------------------------------------------------------ recruiter / admin

    /** Applicants of one job. A recruiter only sees jobs they posted; an admin sees any. */
    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> applicantsOf(Long jobId, AuthenticatedUser actor, Pageable pageable) {
        jobService.loadManageable(jobId, actor);
        return PageResponse.from(applicationRepository.findByJobId(jobId, pageable).map(this::toResponse));
    }

    /** Admin overview of all applications, optionally of one job. */
    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> all(Long jobId, Pageable pageable) {
        return PageResponse.from((jobId == null ? applicationRepository.findAll(pageable)
                : applicationRepository.findByJobId(jobId, pageable)).map(this::toResponse));
    }

    @Transactional
    public ApplicationResponse updateStatus(Long applicationId, StatusUpdateRequest request, AuthenticatedUser actor) {
        if (!REVIEW_STATUSES.contains(request.status())) {
            throw new BadRequestException("Status must be one of " + Arrays.toString(REVIEW_STATUSES.toArray()));
        }
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        jobService.loadManageable(application.getJob().getId(), actor); // ownership / approval check

        application.setStatus(request.status());
        application.setRemarks(request.remarks() == null || request.remarks().isBlank() ? null : request.remarks().trim());
        application.setUpdatedBy(userRepository.getReferenceById(actor.getId()));
        applicationRepository.saveAndFlush(application);
        log.info("Application {} set to {} by user id={}", applicationId, request.status(), actor.getId());
        return toResponse(application);
    }

    // ------------------------------------------------------------------ helpers

    private Student studentOf(AuthenticatedUser actor) {
        return studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));
    }

    /** Null or empty list means every branch may apply; otherwise a case-insensitive match on the comma-separated names. */
    private static boolean branchAllowed(String eligibleBranches, String studentBranch) {
        if (eligibleBranches == null || eligibleBranches.isBlank()) {
            return true;
        }
        return Arrays.stream(eligibleBranches.split(",")).map(String::trim).anyMatch(b -> b.equalsIgnoreCase(studentBranch.trim()));
    }

    private ApplicationResponse toResponse(Application application) {
        Job job = application.getJob();
        Student student = application.getStudent();
        return new ApplicationResponse(application.getId(), job.getId(), job.getTitle(), job.getCompany().getName(),
                student.getFullName(), student.getUser().getEmail(), student.getBranch(), student.getCgpa(),
                application.getStatus(), application.getRemarks(), application.getCreatedAt(), application.getUpdatedAt());
    }
}
