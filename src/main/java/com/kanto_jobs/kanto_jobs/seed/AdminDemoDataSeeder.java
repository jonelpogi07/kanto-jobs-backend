package com.kanto_jobs.kanto_jobs.seed;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.admin-demo.enabled", havingValue = "true")
public class AdminDemoDataSeeder implements CommandLineRunner {
    private static final String TITLE_PREFIX = "QA Seed - ";
    private static final String CITY = "Bamban, Tarlac";
    private static final Set<String> SEED_EMAILS = Set.of(
        "qa.client.mara@kantojobs.test",
        "qa.client.paolo@kantojobs.test",
        "qa.client.nina@kantojobs.test",
        "qa.gigster.lia@kantojobs.test",
        "qa.gigster.ramon@kantojobs.test",
        "qa.gigster.eli@kantojobs.test",
        "qa.gigster.joy@kantojobs.test"
    );
    private static final Set<String> CANONICAL_SKILLS = Set.of(
        JobCategory.ERRANDS_DELIVERY.name(),
        JobCategory.HOME_REPAIR.name(),
        JobCategory.CLEANING.name(),
        JobCategory.EVENTS.name(),
        JobCategory.DIGITAL_ADMIN.name()
    );

    private final UserRepository userRepo;
    private final JobPostRepository jobRepo;
    private final ApplicationRepository applicationRepo;
    private final ReportRepository reportRepo;
    private final AppealRepository appealRepo;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        verifySeedTarget();

        LocalDate today = ManilaTime.today();
        LocalDateTime morning = at(today, 9, 15);
        LocalDateTime afternoon = at(today, 15, 30);
        LocalDateTime yesterdayMorning = at(today.minusDays(1), 8, 45);
        LocalDateTime yesterdayAfternoon = at(today.minusDays(1), 16, 10);
        LocalDateTime thisWeek = at(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), 10, 20);
        LocalDateTime lastSevenDays = at(today.minusDays(5), 13, 5);
        LocalDateTime thisMonth = at(today.withDayOfMonth(1), 11, 0);

        User mara = seedUser("qa.client.mara@kantojobs.test", "Mara", "Santos", "Anupul", true, 34, morning, false, List.of());
        User paolo = seedUser("qa.client.paolo@kantojobs.test", "Paolo", "Reyes", "San Nicolas", true, 0, yesterdayMorning, false, List.of());
        User nina = seedUser("qa.client.nina@kantojobs.test", "Nina", "Flores", "Culubasa", false, 8, afternoon, false, List.of());
        User lia = seedUser(
            "qa.gigster.lia@kantojobs.test", "Lia", "Mendoza", "Anupul", true, 72, thisWeek, true,
            List.of(JobCategory.ERRANDS_DELIVERY.name(), JobCategory.EVENTS.name())
        );
        User ramon = seedUser(
            "qa.gigster.ramon@kantojobs.test", "Ramon", "Cruz", "San Nicolas", true, 15, lastSevenDays, true,
            List.of(JobCategory.HOME_REPAIR.name(), JobCategory.CLEANING.name())
        );
        User eli = seedUser(
            "qa.gigster.eli@kantojobs.test", "Eli", "Navarro", "Culubasa", false, 3, yesterdayAfternoon, true,
            List.of(JobCategory.ERRANDS_DELIVERY.name(), JobCategory.DIGITAL_ADMIN.name())
        );
        User joy = seedUser(
            "qa.gigster.joy@kantojobs.test", "Joy", "Tan", "Anupul", true, 0, thisMonth, true,
            List.of(JobCategory.DIGITAL_ADMIN.name(), JobCategory.EVENTS.name())
        );

        JobPost urgentOpen = seedGig(
            "Morning parcel delivery", mara, JobCategory.ERRANDS_DELIVERY, CompensationType.FIXED,
            450, "Anupul", JobTiming.URGENT, null, JobStatus.OPEN, morning, false
        );
        JobPost scheduledOpen = seedGig(
            "Household help on a specific date", mara, JobCategory.CLEANING, CompensationType.FIXED,
            900, "San Nicolas", JobTiming.SCHEDULED, at(today.plusDays(1), 9, 0),
            JobStatus.OPEN, afternoon, true
        );
        JobPost flexibleInProgress = seedGig(
            "Flexible home repair assistance", paolo, JobCategory.HOME_REPAIR, CompensationType.HOURLY,
            350, "Culubasa", JobTiming.FLEXIBLE, null, JobStatus.IN_PROGRESS, thisWeek, false
        );
        JobPost completedGig = seedGig(
            "Event setup and cleanup", paolo, JobCategory.EVENTS, CompensationType.FIXED,
            1400, "Anupul", JobTiming.SCHEDULED, at(today.minusDays(1), 10, 0),
            JobStatus.COMPLETED, yesterdayAfternoon, false
        );
        JobPost cancelledGig = seedGig(
            "Urgent document pickup", nina, JobCategory.ERRANDS_DELIVERY, CompensationType.FIXED,
            300, "San Nicolas", JobTiming.URGENT, null, JobStatus.CANCELLED, thisMonth, false
        );
        JobPost recentFlexibleGig = seedGig(
            "Flexible digital admin support", mara, JobCategory.DIGITAL_ADMIN, CompensationType.HOURLY,
            280, "Culubasa", JobTiming.FLEXIBLE, null, JobStatus.OPEN, lastSevenDays, true
        );

        Application morningPending = seedApplication(
            urgentOpen, lia, ApplicationStatus.PENDING, morning, "Available this morning; experienced with local deliveries."
        );
        Application morningRejected = seedApplication(
            urgentOpen, joy, ApplicationStatus.REJECTED, thisWeek, "I can help with the parcel route."
        );
        Application scheduledInvited = seedApplication(
            scheduledOpen, ramon, ApplicationStatus.INVITED, afternoon, "I am available for the requested date."
        );
        Application inProgressAccepted = seedApplication(
            flexibleInProgress, ramon, ApplicationStatus.ACCEPTED, thisWeek, "I have the tools and can start this week."
        );
        Application completedAccepted = seedApplication(
            completedGig, lia, ApplicationStatus.ACCEPTED, yesterdayMorning, "I have event setup experience."
        );
        Application cancelledApplication = seedApplication(
            cancelledGig, eli, ApplicationStatus.CANCELLED, thisMonth, "I can collect and deliver the documents."
        );
        Application recentScreening = seedApplication(
            recentFlexibleGig, joy, ApplicationStatus.SCREENING, lastSevenDays, "Comfortable with spreadsheets and scheduling."
        );

        Report pendingReport = seedReport(
            "No-show at Bamban Market",
            "The assigned gigster did not arrive at the agreed meeting point.",
            mara, lia, completedGig, completedAccepted, ReportStatus.PENDING, afternoon, false
        );
        Report appealedReport = seedReport(
            "Unpaid overtime for the home repair gig",
            "The gigster says the completed work exceeded the agreed hours.",
            paolo, ramon, flexibleInProgress, inProgressAccepted, ReportStatus.APPEALED, morning, false
        );
        Report resolvedReport = seedReport(
            "Client changed the pickup location",
            "The parties confirmed the issue was resolved after reviewing the chat.",
            lia, mara, urgentOpen, morningPending, ReportStatus.RESOLVED, yesterdayAfternoon, false
        );
        Report rejectedReport = seedReport(
            "Dispute about the cancelled document pickup",
            "The cancellation was confirmed by both parties before work began.",
            nina, eli, cancelledGig, cancelledApplication, ReportStatus.REJECTED, thisMonth, false
        );
        Report refundedReport = seedReport(
            "GigCoin refund requested for delayed admin support",
            "The client confirmed that the GigCoin should be returned.",
            mara, joy, recentFlexibleGig, recentScreening, ReportStatus.REFUNDED, lastSevenDays, true
        );

        Appeal pendingAppeal = seedAppeal(
            appealedReport, ramon, "I completed the agreed work and included the message timeline.",
            AppealStatus.PENDING, afternoon, null
        );
        Appeal approvedAppeal = seedAppeal(
            resolvedReport, mara, "The pickup location was clarified with the gigster.",
            AppealStatus.APPROVED, yesterdayMorning, yesterdayAfternoon
        );
        Appeal rejectedAppeal = seedAppeal(
            rejectedReport, eli, "I cancelled before the pickup time.",
            AppealStatus.REJECTED, thisMonth, thisMonth.plusHours(2)
        );

        verifyPersistedSeedData(today);
        log.info(
            "Admin QA seed verified. QA users={}, gigs={}, applications={}, reports={}, appeals={}; user IDs={}, gig IDs={}, application IDs={}, report IDs={}, appeal IDs={}",
            SEED_EMAILS.size(),
            List.of(urgentOpen, scheduledOpen, flexibleInProgress, completedGig, cancelledGig, recentFlexibleGig).size(),
            List.of(morningPending, morningRejected, scheduledInvited, inProgressAccepted,
                completedAccepted, cancelledApplication, recentScreening).size(),
            List.of(pendingReport, appealedReport, resolvedReport, rejectedReport, refundedReport).size(),
            List.of(pendingAppeal, approvedAppeal, rejectedAppeal).size(),
            List.of(mara, paolo, nina, lia, ramon, eli, joy).stream().map(User::getId).toList(),
            List.of(urgentOpen, scheduledOpen, flexibleInProgress, completedGig, cancelledGig, recentFlexibleGig)
                .stream().map(JobPost::getId).toList(),
            List.of(morningPending, morningRejected, scheduledInvited, inProgressAccepted,
                completedAccepted, cancelledApplication, recentScreening).stream().map(Application::getId).toList(),
            List.of(pendingReport, appealedReport, resolvedReport, rejectedReport, refundedReport)
                .stream().map(Report::getId).toList(),
            List.of(pendingAppeal, approvedAppeal, rejectedAppeal).stream().map(Appeal::getId).toList()
        );
    }

    private void verifyPersistedSeedData(LocalDate today) {
        List<User> seedUsers = userRepo.findAll().stream()
            .filter(user -> SEED_EMAILS.contains(user.getEmail()))
            .toList();
        List<JobPost> seedGigs = jobRepo.findAll().stream()
            .filter(job -> job.getTitle() != null && job.getTitle().startsWith(TITLE_PREFIX))
            .toList();
        List<Application> seedApplications = applicationRepo.findAll().stream()
            .filter(application -> application.getJob() != null
                && application.getJob().getTitle() != null
                && application.getJob().getTitle().startsWith(TITLE_PREFIX))
            .toList();
        List<Report> seedReports = reportRepo.findAll().stream()
            .filter(report -> report.getJob() != null
                && report.getJob().getTitle() != null
                && report.getJob().getTitle().startsWith(TITLE_PREFIX))
            .toList();
        List<Appeal> seedAppeals = appealRepo.findAll().stream()
            .filter(appeal -> appeal.getReport() != null
                && appeal.getReport().getJob() != null
                && appeal.getReport().getJob().getTitle() != null
                && appeal.getReport().getJob().getTitle().startsWith(TITLE_PREFIX))
            .toList();

        if (seedUsers.size() != 7 || seedGigs.size() != 6 || seedApplications.size() != 7
            || seedReports.size() != 5 || seedAppeals.size() != 3) {
            throw new IllegalStateException("Admin QA seed verification failed: unexpected persisted record counts.");
        }
        boolean hasNonCanonicalGigsterSkills = seedUsers.stream()
            .filter(user -> user.getEmail().startsWith("qa.gigster."))
            .anyMatch(user -> user.getSkills() == null
                || user.getSkills().isEmpty()
                || user.getSkills().stream().anyMatch(skill -> !CANONICAL_SKILLS.contains(skill)));
        if (hasNonCanonicalGigsterSkills) {
            throw new IllegalStateException("Admin QA seed verification failed: gigster skills are not canonical.");
        }
        Set<Long> userIds = seedUsers.stream().map(User::getId).collect(java.util.stream.Collectors.toSet());
        Set<Long> gigIds = seedGigs.stream().map(JobPost::getId).collect(java.util.stream.Collectors.toSet());
        Set<Long> applicationIds = seedApplications.stream()
            .map(Application::getId).collect(java.util.stream.Collectors.toSet());
        Set<Long> reportIds = seedReports.stream().map(Report::getId).collect(java.util.stream.Collectors.toSet());
        boolean brokenApplication = seedApplications.stream().anyMatch(application ->
            application.getId() == null
                || application.getJob() == null
                || !gigIds.contains(application.getJob().getId())
                || application.getApplicant() == null
                || !userIds.contains(application.getApplicant().getId()));
        boolean brokenReport = seedReports.stream().anyMatch(report ->
            report.getId() == null
                || report.getReporter() == null
                || !userIds.contains(report.getReporter().getId())
                || report.getTargetUser() == null
                || !userIds.contains(report.getTargetUser().getId())
                || report.getJob() == null
                || !gigIds.contains(report.getJob().getId())
                || report.getApplication() == null
                || !applicationIds.contains(report.getApplication().getId()));
        boolean brokenAppeal = seedAppeals.stream().anyMatch(appeal ->
            appeal.getId() == null
                || appeal.getReport() == null
                || !reportIds.contains(appeal.getReport().getId())
                || appeal.getAppellant() == null
                || !userIds.contains(appeal.getAppellant().getId()));
        if (brokenApplication || brokenReport || brokenAppeal) {
            throw new IllegalStateException("Admin QA seed verification failed: a seeded relationship is incomplete.");
        }

        boolean hasMorningAndAfternoonRecords = seedUsers.stream()
            .anyMatch(user -> hasTimeOfDay(user.getCreatedAt(), today, true))
            && seedUsers.stream().anyMatch(user -> hasTimeOfDay(user.getCreatedAt(), today, false))
            && seedGigs.stream().anyMatch(gig -> hasTimeOfDay(gig.getCreatedAt(), today, true))
            && seedGigs.stream().anyMatch(gig -> hasTimeOfDay(gig.getCreatedAt(), today, false))
            && seedApplications.stream().anyMatch(application -> hasTimeOfDay(application.getCreatedAt(), today, true))
            && seedApplications.stream().anyMatch(application -> hasTimeOfDay(application.getCreatedAt(), today, false))
            && seedReports.stream().anyMatch(report -> hasTimeOfDay(report.getReportedAt(), today, true))
            && seedReports.stream().anyMatch(report -> hasTimeOfDay(report.getReportedAt(), today, false));
        if (!hasMorningAndAfternoonRecords) {
            throw new IllegalStateException("Admin QA seed verification failed: today's morning/afternoon records are missing.");
        }

        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.plusDays(1).atStartOfDay();
        String midnightKey = "000000.000000";
        String noonKey = "120000.000000";
        var page = PageRequest.of(0, 100);
        List<JobPost> morningGigs = jobRepo.searchAllForAdmin(
            false, JobStatus.OPEN, "", "", "", false, false, false, startOfDay,
            false, startOfDay, false, endOfDay, true, midnightKey, true, noonKey, true, page
        ).getContent();
        List<User> morningUsers = userRepo.searchAllForAdmin(
            "", false, Role.USER, false, true, "ALL", false, false, false, startOfDay,
            false, endOfDay, true, midnightKey, true, noonKey, true, page
        ).getContent();
        if (morningGigs.stream().noneMatch(gig -> gig.getId().equals(seedGigs.stream()
                .filter(item -> item.getTitle().equals(TITLE_PREFIX + "Morning parcel delivery"))
                .findFirst().orElseThrow().getId()))
            || morningGigs.stream().anyMatch(gig -> gig.getId().equals(seedGigs.stream()
                .filter(item -> item.getTitle().equals(TITLE_PREFIX + "Household help on a specific date"))
                .findFirst().orElseThrow().getId()))
            || morningUsers.stream().noneMatch(user -> "qa.client.mara@kantojobs.test".equals(user.getEmail()))
            || morningUsers.stream().anyMatch(user -> "qa.client.nina@kantojobs.test".equals(user.getEmail()))) {
            throw new IllegalStateException("Admin QA seed verification failed: morning cutoff did not exclude afternoon data.");
        }
    }

    private static boolean hasTimeOfDay(LocalDateTime timestamp, LocalDate date, boolean morning) {
        return timestamp != null
            && timestamp.toLocalDate().equals(date)
            && (morning ? timestamp.toLocalTime().isBefore(LocalTime.NOON)
                : !timestamp.toLocalTime().isBefore(LocalTime.NOON));
    }

    private void verifySeedTarget() {
        long unrelatedUsers = userRepo.findAll().stream()
            .filter(user -> user.getRole() != Role.ADMIN && !SEED_EMAILS.contains(user.getEmail()))
            .count();
        long unrelatedGigs = jobRepo.findAll().stream()
            .filter(job -> job.getTitle() == null || !job.getTitle().startsWith(TITLE_PREFIX))
            .count();
        long unrelatedApplications = applicationRepo.findAll().stream()
            .filter(application -> application.getJob() == null
                || application.getJob().getTitle() == null
                || !application.getJob().getTitle().startsWith(TITLE_PREFIX))
            .count();
        long unrelatedReports = reportRepo.findAll().stream()
            .filter(report -> report.getJob() == null
                || report.getJob().getTitle() == null
                || !report.getJob().getTitle().startsWith(TITLE_PREFIX))
            .count();
        long unrelatedAppeals = appealRepo.findAll().stream()
            .filter(appeal -> appeal.getReport() == null
                || appeal.getReport().getJob() == null
                || appeal.getReport().getJob().getTitle() == null
                || !appeal.getReport().getJob().getTitle().startsWith(TITLE_PREFIX))
            .count();

        if (unrelatedUsers + unrelatedGigs + unrelatedApplications + unrelatedReports + unrelatedAppeals > 0) {
            throw new IllegalStateException(
                "Refusing to seed demo data: the configured database contains records outside the QA seed set."
            );
        }
    }

    private User seedUser(
        String email,
        String firstName,
        String lastName,
        String barangay,
        boolean enabled,
        int gigCoins,
        LocalDateTime createdAt,
        boolean gigster,
        List<String> skills
    ) {
        User user = userRepo.findByEmail(email).orElseGet(User::new);
        user.setEmail(email);
        if (user.getId() == null) {
            user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        }
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setRole(Role.USER);
        user.setEnabled(enabled);
        user.setGigCoins(gigCoins);
        user.setBarangay(barangay);
        user.setCity(CITY);
        user.setCreatedAt(createdAt);
        user.setUpdatedAt(createdAt);
        user.setPhone(null);
        user.setCompletedGigs(gigster ? 2 : 0);
        user.setRatingAverage(gigster ? 4.7 : 0.0);
        user.setRatingCount(gigster ? 3 : 0);
        user.setIsNegotiable(gigster);
        user.setPhoneVerified(enabled);
        user.setRateType(gigster ? GigsterRateType.both : null);
        user.setSkills(skills);
        user.setAvailableDays(gigster ? List.of("Monday", "Wednesday", "Friday") : List.of());
        return userRepo.save(user);
    }

    private JobPost seedGig(
        String title,
        User poster,
        JobCategory category,
        CompensationType compensationType,
        double amount,
        String barangay,
        JobTiming timing,
        LocalDateTime scheduledAt,
        JobStatus status,
        LocalDateTime createdAt,
        boolean negotiable
    ) {
        String seededTitle = TITLE_PREFIX + title;
        JobPost job = jobRepo.findByPosterId(poster.getId()).stream()
            .filter(existing -> seededTitle.equals(existing.getTitle()))
            .findFirst()
            .orElseGet(JobPost::new);
        job.setTitle(seededTitle);
        job.setDescription("QA seed gig for checking Admin filters, connected records, and Excel exports.");
        job.setCategory(category);
        job.setCompensationType(compensationType);
        job.setAmount(amount);
        job.setPaymentMethods(List.of(PaymentMethod.CASH, PaymentMethod.GCASH));
        job.setBarangay(barangay);
        job.setCity(CITY);
        job.setLandmark("Near the barangay hall");
        job.setTiming(timing);
        job.setScheduledAt(scheduledAt);
        job.setEstimatedDuration("2 hours");
        job.setStatus(status);
        job.setPoster(poster);
        job.setApplicantCount(0);
        job.setAcceptedApplicationId(null);
        job.setImages(List.of());
        job.setCreatedAt(createdAt);
        job.setUpdatedAt(createdAt);
        job.setIsNegotiable(negotiable);
        job.setGigCoinRefunded(false);
        return jobRepo.save(job);
    }

    private Application seedApplication(
        JobPost job,
        User applicant,
        ApplicationStatus status,
        LocalDateTime createdAt,
        String pitch
    ) {
        Application application = applicationRepo.findByJobId(job.getId()).stream()
            .filter(existing -> existing.getApplicant() != null
                && applicant.getId().equals(existing.getApplicant().getId()))
            .findFirst()
            .orElseGet(Application::new);
        application.setJob(job);
        application.setApplicant(applicant);
        application.setStatus(status);
        application.setPitch(pitch);
        application.setCreatedAt(createdAt);
        application.setReportId(null);
        application.setReportedByMe(false);
        Application saved = applicationRepo.save(application);

        List<Application> jobApplications = applicationRepo.findByJobId(job.getId());
        job.setApplicantCount(jobApplications.size());
        if (status == ApplicationStatus.ACCEPTED) {
            job.setAcceptedApplicationId(saved.getId());
        }
        jobRepo.save(job);
        return saved;
    }

    private Report seedReport(
        String reason,
        String note,
        User reporter,
        User targetUser,
        JobPost job,
        Application application,
        ReportStatus status,
        LocalDateTime reportedAt,
        boolean refunded
    ) {
        Report report = reportRepo.findByJobId(job.getId()).stream()
            .filter(existing -> reason.equals(existing.getReason()))
            .findFirst()
            .orElseGet(Report::new);
        report.setReporter(reporter);
        report.setTargetUser(targetUser);
        report.setJob(job);
        report.setApplication(application);
        report.setReason(reason);
        report.setNote(note);
        report.setStatus(status);
        report.setReportedAt(reportedAt);
        report.setAppealDeadline(reportedAt.plusDays(7));
        report.setAppealedAt(status == ReportStatus.APPEALED ? reportedAt.plusHours(1) : null);
        report.setRefunded(refunded);
        report.setRefundedAt(refunded ? reportedAt.plusHours(1) : null);
        Report saved = reportRepo.save(report);

        job.setReportId(saved.getId());
        job.setReportedAt(reportedAt);
        job.setAppealDeadline(saved.getAppealDeadline());
        job.setGigCoinRefunded(refunded);
        job.setRefundedAt(saved.getRefundedAt());
        jobRepo.save(job);

        application.setReportId(saved.getId());
        application.setReportedByMe(application.getApplicant() != null
            && reporter.getId().equals(application.getApplicant().getId()));
        applicationRepo.save(application);
        return saved;
    }

    private Appeal seedAppeal(
        Report report,
        User appellant,
        String reason,
        AppealStatus status,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt
    ) {
        Appeal appeal = appealRepo.findByReportId(report.getId()).orElseGet(Appeal::new);
        appeal.setReport(report);
        appeal.setAppellant(appellant);
        appeal.setReason(reason);
        appeal.setEvidence(List.of());
        appeal.setStatus(status);
        appeal.setCreatedAt(createdAt);
        appeal.setReviewedAt(reviewedAt);
        return appealRepo.save(appeal);
    }

    private static LocalDateTime at(LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute));
    }
}
