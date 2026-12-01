package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.mapper.ApplicationMapper;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import com.kanto_jobs.kanto_jobs.repository.ApplicationRepository;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import com.kanto_jobs.kanto_jobs.repository.ReportRepository;
import com.kanto_jobs.kanto_jobs.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class JobController {
    private static final Logger log = LoggerFactory.getLogger(JobController.class);
    private final JobPostRepository jobRepo;
    private final UserRepository userRepo;
    private final ApplicationRepository applicationRepo;
    private final ReportRepository reportRepo;
    private final ReviewRepository reviewRepo;
    private final CurrentUser currentUser;
    private final com.kanto_jobs.kanto_jobs.service.ChatNotificationService chatNotificationService;

    @GetMapping
    public Page<JobPostDTO> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) JobCategory category,
            @RequestParam(required = false) String barangay,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Double minPay,
            @RequestParam(required = false) List<CompensationType> compensationTypes,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
            page,
            size,
            org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Order.asc("timing"),
                org.springframework.data.domain.Sort.Order.desc("createdAt")));
        return jobRepo.searchOpenJobs(
                q != null && !q.isBlank() ? q : "",
                category,
                barangay != null && !barangay.isBlank() ? barangay : "",
                city != null && !city.isBlank() ? city : "",
                minPay,
                compensationTypes,
                pageable)
            .map(this::toDto);
    }

    @GetMapping("/{id}")
    public JobPostDTO get(@PathVariable Long id) {
        return toDto(jobRepo.findById(id).orElseThrow());
    }

    @PostMapping
    public JobPostDTO create(@RequestBody CreateJobPostRequest req) {
        User u = currentUser.requireNonAdmin();
        // Deduct 1 GigCoin for posting a gig
        int currentCoins = u.getGigCoins() != null ? u.getGigCoins() : 0;
        if (currentCoins < 1) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Insufficient GigCoins to post a gig (1 GigCoin required)");
        }
        u.setGigCoins(currentCoins - 1);
        userRepo.save(u);
        
        validateImages(req.getImages());
        log.info("Creating gig with {} image(s)", req.getImages() != null ? req.getImages().size() : 0);
        
        JobPost j = JobPost.builder()
            .title(req.getTitle()).description(req.getDescription()).category(req.getCategory())
            .compensationType(req.getCompensationType()).amount(req.getAmount()).paymentMethods(req.getPaymentMethods())
            .barangay(req.getBarangay()).city(req.getCity()).landmark(req.getLandmark())
            .timing(req.getTiming())
            .scheduledAt(req.getScheduledAt()).estimatedDuration(req.getEstimatedDuration())
            .images(req.getImages()).isNegotiable(req.getIsNegotiable())
            .poster(u).status(JobStatus.OPEN).build();
        jobRepo.save(j);
        return toDto(j);
    }

    @PutMapping("/{id}")
    public JobPostDTO update(@PathVariable Long id, @RequestBody UpdateJobPostRequest req) {
        JobPost j = jobRepo.findById(id).orElseThrow();
        User currentUserObj = currentUser.get();
        if (!j.getPoster().getId().equals(currentUserObj.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Only the owner can edit this gig");
        }
        j.setTitle(req.getTitle()); j.setDescription(req.getDescription()); j.setCategory(req.getCategory());
        j.setCompensationType(req.getCompensationType()); j.setAmount(req.getAmount()); j.setPaymentMethods(req.getPaymentMethods());
        j.setBarangay(req.getBarangay()); j.setCity(req.getCity()); j.setLandmark(req.getLandmark());
        j.setTiming(req.getTiming());
        j.setScheduledAt(req.getScheduledAt()); j.setEstimatedDuration(req.getEstimatedDuration());
        validateImages(req.getImages());
        log.info("Updating gig id={} with {} image(s)", id, req.getImages() != null ? req.getImages().size() : 0);
        j.setImages(req.getImages()); j.setIsNegotiable(req.getIsNegotiable());
        j.setUpdatedAt(ManilaTime.now());
        jobRepo.save(j);
        return toDto(j);
    }

    @GetMapping("/mine")
    public Page<JobPostDTO> mine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long uid = currentUser.get().getId();
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt")));
        return jobRepo.findByPosterId(uid, pageable).map(this::toDto);
    }

    @PostMapping("/{id}/complete")
    public JobPostDTO complete(@PathVariable Long id) {
        JobPost j = jobRepo.findById(id).orElseThrow();
        j.setStatus(JobStatus.COMPLETED); j.setUpdatedAt(ManilaTime.now());
        jobRepo.save(j);
        return toDto(j);
    }

    @PostMapping("/{id}/cancel")
    public JobPostDTO cancel(@PathVariable Long id) {
        JobPost j = jobRepo.findById(id).orElseThrow();
        // Only the poster can cancel
        User poster = currentUser.get();
        if (!j.getPoster().getId().equals(poster.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Only the poster can cancel this gig");
        }
        
        // Refund 1 GigCoin if no applicants have applied
        if ((j.getApplicantCount() == null || j.getApplicantCount() == 0) && j.getStatus() == JobStatus.OPEN) {
            poster.setGigCoins((poster.getGigCoins() == null ? 0 : poster.getGigCoins()) + 1);
            userRepo.save(poster);
        }
        
        j.setStatus(JobStatus.CANCELLED); 
        j.setUpdatedAt(ManilaTime.now());
        jobRepo.save(j);
        return toDto(j);
    }

@Transactional
    @PostMapping("/{id}/apply")
    public ApplicationDTO apply(@PathVariable Long id, @RequestBody(required = false) java.util.Map<String,String> body) {
    User u = currentUser.requireNonAdmin();
    JobPost j = jobRepo.findByIdForUpdate(id).orElseThrow();
    Application existing = applicationRepo.findFirstByJobIdAndApplicantIdAndStatusInOrderByCreatedAtDesc(
            id,
            u.getId(),
            List.of(ApplicationStatus.PENDING, ApplicationStatus.INVITED,
                ApplicationStatus.SCREENING, ApplicationStatus.ACCEPTED))
        .orElse(null);
    if (existing != null) {
        return ApplicationMapper.toDto(existing);
    }
        Application a = Application.builder().job(j).applicant(u).pitch(body != null ? body.getOrDefault("pitch","") : "").build();
        applicationRepo.save(a);
        j.setApplicantCount((j.getApplicantCount()==null?0:j.getApplicantCount())+1);
        jobRepo.save(j);
        chatNotificationService.postApplicationNotice(a);
        return ApplicationMapper.toDto(a);
    }

@Transactional
    @PostMapping("/{id}/report-no-show")
    public JobPostDTO reportNoShow(@PathVariable Long id) {
        JobPost j = jobRepo.findById(id).orElseThrow();
        User u = currentUser.get();
        // Check if user is the poster
        if (!j.getPoster().getId().equals(u.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Only the poster can report no-show");
        }
        // Create report
        Report r = Report.builder()
            .reporter(u)
            .targetUser(j.getAcceptedApplicationId() != null 
                ? applicationRepo.findById(j.getAcceptedApplicationId()).map(Application::getApplicant).orElse(null)
                : null)
            .job(j)
            .application(j.getAcceptedApplicationId() != null 
                ? applicationRepo.findById(j.getAcceptedApplicationId()).orElse(null)
                : null)
            .reason("No-show reported by client")
            .status(ReportStatus.PENDING)
            .reportedAt(ManilaTime.now())
            .appealDeadline(ManilaTime.now().plusHours(24))
            .build();
        reportRepo.save(r);
        // Update job with report info
        j.setReportId(r.getId());
        j.setReportedAt(ManilaTime.now());
        j.setAppealDeadline(ManilaTime.now().plusHours(24));
        jobRepo.save(j);
        chatNotificationService.postReportNotice(r, "Client");
        return toDto(j);
    }

    @Transactional
    @PostMapping("/{jobId}/invite-gigster")
    public ApplicationDTO inviteGigster(@PathVariable Long jobId, @RequestBody java.util.Map<String, Object> body) {
        User poster = currentUser.requireNonAdmin();
        JobPost j = jobRepo.findById(jobId).orElseThrow();
        if (!j.getPoster().getId().equals(poster.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Only the poster can invite gigsters to this gig");
        }
        Object rawId = body != null ? body.get("id") : null;
        if (!(rawId instanceof Number)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "A gigster id is required");
        }
        Long gigsterId = ((Number) rawId).longValue();
        if (gigsterId.equals(poster.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "You cannot invite yourself to your own gig");
        }
        User gigster = userRepo.findById(gigsterId).orElseThrow();
        boolean alreadyInvited = applicationRepo.findByJobId(jobId).stream()
            .filter(a -> a.getApplicant() != null && gigsterId.equals(a.getApplicant().getId()))
            .anyMatch(a -> a.getStatus() == ApplicationStatus.INVITED
                || a.getStatus() == ApplicationStatus.PENDING
                || a.getStatus() == ApplicationStatus.SCREENING
                || a.getStatus() == ApplicationStatus.ACCEPTED);
        if (alreadyInvited) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "That gigster has already been invited or applied");
        }
        Application a = Application.builder()
            .job(j)
            .applicant(gigster)
            .status(ApplicationStatus.INVITED)
            .build();
        applicationRepo.save(a);
        chatNotificationService.postInvitationNotice(a.getId(), poster, gigster, j.getTitle());
        return ApplicationMapper.toDto(a);
    }

    @PostMapping("/search-nearby-gigsters")
    public SearchNearbyGigstersResponse searchNearbyGigsters(@RequestBody SearchNearbyGigstersRequest req) {
        User current = currentUser.getOrNull();
        Long currentUserId = current != null ? current.getId() : -1L;
        boolean anyLocation = Boolean.TRUE.equals(req.getAnyLocation());
        String barangay = anyLocation ? "" : req.getBarangay() != null ? req.getBarangay()
            : (current != null ? current.getBarangay() : null);
        String city = anyLocation ? "" : req.getCity() != null ? req.getCity()
            : (current != null ? current.getCity() : null);
        if (!anyLocation && (barangay == null || barangay.isBlank() || city == null || city.isBlank())) {
            return new SearchNearbyGigstersResponse(List.of(), 0);
        }
        List<NearbyGigsterDTO> gigsters = userRepo.findNearbyByBarangayAndCity(
                barangay != null ? barangay : "",
                city != null ? city : "",
                currentUserId,
                anyLocation
            )
            .stream()
            .filter(u -> req.getCategory() == null || (u.getSkills() != null && u.getSkills().stream()
                .anyMatch(skill -> skill.equalsIgnoreCase(req.getCategory().name())
                    || skill.equalsIgnoreCase(req.getCategory().name().replace('_', ' '))
                    || skill.toLowerCase().contains(req.getCategory().name().toLowerCase().replace('_', ' ')))))
            .map(this::toNearbyGigsterDto)
            .collect(Collectors.toList());
        return new SearchNearbyGigstersResponse(gigsters, gigsters.size());
    }

    private NearbyGigsterDTO toNearbyGigsterDto(User u) {
        String fullName = ((u.getFirstName() != null ? u.getFirstName() : "") + " " +
            (u.getLastName() != null ? u.getLastName() : "")).trim();
        return NearbyGigsterDTO.builder()
            .id(u.getId())
            .fullName(fullName)
            .avatarUrl(u.getProfileImage())
            .barangay(u.getBarangay())
            .city(u.getCity())
            .ratingAverage(u.getRatingAverage() != null ? u.getRatingAverage() : 0.0)
            .ratingCount(u.getRatingCount() != null ? u.getRatingCount() : 0)
            .completedGigs(u.getCompletedGigs() != null ? u.getCompletedGigs() : 0)
            .phoneVerified(Boolean.TRUE.equals(u.getPhoneVerified()))
            .skills(u.getSkills() != null ? u.getSkills() : List.of())
            .isNegotiable(Boolean.TRUE.equals(u.getIsNegotiable()))
            .build();
    }

    private void validateImages(List<String> images) {
        if (images == null) return;
        for (String image : images) {
            if (image != null && image.startsWith("data:image/")) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Base64 image data URLs are not allowed. Upload images via POST /api/v1/uploads/gig and submit the returned Cloudinary URL instead.");
            }
        }
    }

    private JobPostDTO toDto(JobPost j) {
        String first = j.getPoster().getFirstName() != null ? j.getPoster().getFirstName() : "";
        String last = j.getPoster().getLastName() != null ? j.getPoster().getLastName() : "";
        UserSummaryDTO poster = UserSummaryDTO.builder().id(j.getPoster().getId())
            .fullName((first + " " + last).trim())
            .avatarUrl(j.getPoster().getProfileImage()).barangay(j.getPoster().getBarangay()).city(j.getPoster().getCity())
            .phoneVerified(false).ratingAverage(0.0).ratingCount(0).completedGigs(0).build();
        
        // Check if current user has reported this job
        boolean reportedByMe = false;
        User current = currentUser.getOrNull();
        if (j.getReportId() != null && current != null) {
            // Check if current user is the reporter
            reportedByMe = reportRepo.existsByIdAndReporterId(j.getReportId(), current.getId());
        }
        
        return JobPostDTO.builder().id(j.getId()).title(j.getTitle()).description(j.getDescription())
            .category(j.getCategory()).compensationType(j.getCompensationType()).amount(j.getAmount())
            .paymentMethods(j.getPaymentMethods()).barangay(j.getBarangay()).city(j.getCity()).landmark(j.getLandmark())
            .timing(j.getTiming())
            .scheduledAt(j.getScheduledAt()).estimatedDuration(j.getEstimatedDuration()).status(j.getStatus())
            .poster(poster).applicantCount(j.getApplicantCount()).acceptedApplicationId(j.getAcceptedApplicationId())
            .images(j.getImages()).createdAt(j.getCreatedAt()).updatedAt(j.getUpdatedAt())
            .isNegotiable(j.getIsNegotiable()).reportedByMe(reportedByMe).build();
    }
}