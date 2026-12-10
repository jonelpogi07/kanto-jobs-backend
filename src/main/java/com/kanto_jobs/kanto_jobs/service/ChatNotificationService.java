package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.ChatMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;

/**
 * Posts system notification cards (report / appeal) into the chat thread that
 * belongs to a report. Report threads use a negative id (-reportId) so they do
 * not collide with application threads.
 */
@Service
@RequiredArgsConstructor
public class ChatNotificationService {
    /** Gig-level system threads for the poster use ids at or below -GIG_THREAD_BASE; report threads use -reportId. */
    public static final long GIG_THREAD_BASE = 1_000_000_000L;
    /** Stay threads sit below the gig range; report threads stay above it. */
    public static final long STAY_THREAD_BASE = 2_000_000_000L;

    public static long gigThreadId(Long jobId) { return -(GIG_THREAD_BASE + jobId); }

    public static long stayThreadId(Long bookingId) { return -(STAY_THREAD_BASE + bookingId); }

    public static boolean isStayThread(Long threadId) { return threadId != null && threadId <= -STAY_THREAD_BASE; }

    public static boolean isGigThread(Long threadId) {
        return threadId != null && threadId <= -GIG_THREAD_BASE && threadId > -STAY_THREAD_BASE;
    }

    private final ChatMessageRepository msgRepo;
    private final ObjectMapper objectMapper;

    @Transactional
    public void postReportNotice(Report report, String reporterRole) {
        if (report.getApplication() == null) return; // no thread to post into
        JobPost job = report.getJob();
        User target = report.getTargetUser();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reportId", report.getId());
        data.put("jobId", job != null ? job.getId() : null);
        data.put("jobTitle", job != null ? job.getTitle() : null);
        data.put("reporterId", report.getReporter() != null ? report.getReporter().getId() : null);
        data.put("targetUserId", target != null ? target.getId() : null);
        data.put("reporterRole", reporterRole);
        data.put("status", report.getStatus() != null ? report.getStatus().name() : "PENDING");
        data.put("appealDeadline", report.getAppealDeadline() != null ? report.getAppealDeadline().toString() : null);
        data.put("reason", report.getReason());
        data.put("note", report.getNote());

        String body = "Report filed: " + (report.getReason() == null ? "No-show reported" : report.getReason())
            + ". The reported party has 24 hours to appeal.";
        save(-report.getId(), body, MessageType.REPORT, data);
    }

    @Transactional
    public void postAppealNotice(Appeal appeal, Report report) {
        if (report.getApplication() == null) return;
        JobPost job = report.getJob();
        User appellant = appeal.getAppellant();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("appealId", appeal.getId());
        data.put("reportId", report.getId());
        data.put("jobId", job != null ? job.getId() : null);
        data.put("jobTitle", job != null ? job.getTitle() : null);
        data.put("appellantId", appellant != null ? appellant.getId() : null);
        data.put("status", appeal.getStatus() != null ? appeal.getStatus().name() : "PENDING");
        data.put("reason", appeal.getReason());
        data.put("evidenceCount", appeal.getEvidence() != null ? appeal.getEvidence().size() : 0);

        String role = appellant != null && job != null && appellant.getId().equals(job.getPoster().getId())
            ? "the client" : "the gigster";
        String body = "Appeal submitted by " + role + " — Under Review.";
        save(-report.getId(), body, MessageType.APPEAL, data);
    }

    @Transactional
    public void postReportOutcome(Report report) {
        if (report.getApplication() == null) return; // no thread to post into
        JobPost job = report.getJob();
        String status = report.getStatus() != null ? report.getStatus().name() : "RESOLVED";
        String jobTitle = job != null ? job.getTitle() : "the gig";

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "report-outcome:" + report.getId() + ":" + status);
        data.put("reportId", report.getId());
        data.put("jobId", job != null ? job.getId() : null);
        data.put("jobTitle", jobTitle);
        data.put("status", status);

        String body;
        if ("REJECTED".equals(status)) {
            body = "Admin decision on Report #" + report.getId() + " for '" + jobTitle
                + "': Report rejected. The appeal window is now closed and no GigCoin penalty/refund was applied.";
        } else {
            body = "Admin decision on Report #" + report.getId() + " for '" + jobTitle
                + "': Dispute resolved. GigCoin escrow/refund adjustments have been finalized.";
        }
        // Idempotent: saveSystemEvent dedupes on the eventKey so repeated clicks never double-post.
        saveSystemEvent(-report.getId(), body, data);
    }

    @Transactional
    public void postInvitationNotice(Long threadId, User poster, User gigster, String jobTitle) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "invitation:" + threadId);
        data.put("gigsterId", gigster.getId());
        data.put("posterId", poster.getId());
        data.put("posterName", poster.getFirstName() + " " + poster.getLastName());
        data.put("jobTitle", jobTitle);
        String posterName = poster.getFirstName() + " " + poster.getLastName();
        String body = posterName + " invited you to apply for \"" + jobTitle + "\". Open the gig to accept or decline.";
        saveSystemEvent(threadId, body, data);
    }

    @Transactional
    public void postOfferNotice(Application application) {
        Long threadId = application.getId();
        User poster = application.getJob().getPoster();
        JobPost job = application.getJob();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "offer:" + threadId);
        data.put("applicationId", threadId);
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        data.put("posterId", poster.getId());
        // Quote the agreed price; the budget itself only moves when the gigster accepts.
        Double amount = application.getQuoteAmount() != null ? application.getQuoteAmount() : job.getAmount();
        String price = amount != null ? " at \u20B1" + String.format("%,.0f", amount) : "";
        saveSystemEvent(threadId, fullName(poster) + " offered you \"" + job.getTitle() + "\"" + price
            + ". Open the gig to accept or decline.", data);
    }

    @Transactional
    public void postDirectServiceRequestNotice(Application application) {
        Long threadId = application.getId();
        User client = application.getJob().getPoster();
        User provider = application.getApplicant();
        String clientName = fullName(client);
        String jobTitle = application.getJob().getTitle();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "direct-service-request:" + threadId);
        data.put("applicationId", threadId);
        data.put("jobId", application.getJob().getId());
        data.put("jobTitle", jobTitle);
        data.put("providerId", provider.getId());
        data.put("clientId", client.getId());
        saveSystemEvent(threadId, clientName + " requested your service for \"" + jobTitle
            + "\". Open My Gigs to accept or decline.", data);
    }

    @Transactional
    public void postApplicationNotice(Application application) {
        Long threadId = application.getId();
        User gigster = application.getApplicant();
        JobPost job = application.getJob();
        String gigsterName = fullName(gigster);
        String body = gigsterName + " applied to \"" + job.getTitle() + "\".";
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "application:" + threadId);
        data.put("applicationId", threadId);
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        data.put("gigsterId", gigster.getId());
        data.put("gigsterName", gigsterName);
        saveSystemEvent(threadId, body, data);
    }

    /** The gigster confirmed the poster's hire offer. */
    @Transactional
    public void postOfferAcceptedNotice(Application application) {
        postAcceptedNotice(application, "offer");
    }

    @Transactional
    public void postInvitationAcceptedNotice(Application application) {
        postAcceptedNotice(application, "invitation");
    }

    private void postAcceptedNotice(Application application, String what) {
        Long threadId = application.getId();
        User gigster = application.getApplicant();
        JobPost job = application.getJob();
        String gigsterName = fullName(gigster);
        String body = gigsterName + " accepted your " + what + " for \"" + job.getTitle() + "\".";
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "invitation-accepted:" + threadId);
        data.put("applicationId", threadId);
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        data.put("gigsterId", gigster.getId());
        data.put("gigsterName", gigsterName);
        saveSystemEvent(threadId, body, data);
    }

    /** A new price is on the table: tells the other side it is their turn. */
    @Transactional
    public void postCounterOfferNotice(Application application) {
        Long threadId = application.getId();
        JobPost job = application.getJob();
        boolean fromPoster = application.getOfferBy() == OfferEntry.Party.POSTER;
        User sender = fromPoster ? job.getPoster() : application.getApplicant();
        Map<String, Object> data = new LinkedHashMap<>();
        // Offer id in the key: every counteroffer is its own event, not a duplicate.
        data.put("eventKey", "counter-offer:" + threadId + ":" + application.activeOfferId());
        data.put("applicationId", threadId);
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        data.put("amount", application.getQuoteAmount());
        data.put("offerBy", application.getOfferBy().name());
        saveSystemEvent(threadId, fullName(sender) + " sent a counteroffer of " + peso(application.getQuoteAmount())
            + " for \"" + job.getTitle() + "\". Open My Gigs to accept, counter or decline.", data);
    }

    /** The gigster accepted the poster's counteroffer, which hires them at that price. */
    @Transactional
    public void postCounterOfferAcceptedNotice(Application application) {
        Long threadId = application.getId();
        JobPost job = application.getJob();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "counter-offer-accepted:" + threadId);
        data.put("applicationId", threadId);
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        data.put("amount", application.getQuoteAmount());
        saveSystemEvent(threadId, fullName(application.getApplicant()) + " accepted your counteroffer of "
            + peso(application.getQuoteAmount()) + " for \"" + job.getTitle() + "\". The gig is now in progress.", data);
    }

    private static String peso(Double amount) {
        return amount == null ? "" : "₱" + String.format("%,.0f", amount);
    }

    /** The gigster dropped an offer that carried an agreed price, so the client's budget was restored. */
    @Transactional
    public void postOfferEndedNotice(Application application, boolean declined) {
        Long threadId = application.getId();
        User gigster = application.getApplicant();
        JobPost job = application.getJob();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "offer-ended:" + threadId + (declined ? ":declined" : ":withdrawn"));
        data.put("applicationId", threadId);
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        data.put("gigsterId", gigster.getId());
        String price = job.getAmount() != null ? " Your budget is back to \u20B1" + String.format("%,.0f", job.getAmount()) + "." : "";
        String body = fullName(gigster)
            + (declined ? " declined your offer for \"" : " withdrew their application for \"")
            + job.getTitle() + "\"." + price;
        saveSystemEvent(threadId, body, data);
    }

    @Transactional
    public void postWithdrawalNotice(Long threadId, User gigster, String jobTitle) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("gigsterId", gigster.getId());
        data.put("gigsterName", gigster.getFirstName() + " " + gigster.getLastName());
        data.put("jobTitle", jobTitle);
        String body = gigster.getFirstName() + " " + gigster.getLastName() + " withdrew from \"" + jobTitle + "\".";
        save(threadId, body, MessageType.SYSTEM, data);
    }

    /** System notice for the poster of a gig that was closed because its scheduled time passed (works with no applicants). */
    @Transactional
    public void postGigExpiredNoticeToPoster(JobPost job) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "gig-expired-poster:" + job.getId());
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        saveSystemEvent(gigThreadId(job.getId()),
            "\"" + job.getTitle() + "\" was closed because its scheduled time has passed.", data);
    }

    /** Tells everyone in an application thread that the gig was closed because its scheduled time passed. */
    @Transactional
    public void postGigExpiredNotice(Application application) {
        JobPost job = application.getJob();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventKey", "gig-expired:" + application.getId());
        data.put("jobId", job.getId());
        data.put("jobTitle", job.getTitle());
        saveSystemEvent(application.getId(),
            "\"" + job.getTitle() + "\" was closed because its scheduled time has passed.", data);
    }

    /** System notice in a stay's chat thread (guest and property owner both see it). */
    @Transactional
    public void postStayNotice(StayBooking booking, String body) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bookingId", booking.getId());
        data.put("propertyId", booking.getProperty() != null ? booking.getProperty().getId() : null);
        data.put("status", booking.getStatus() != null ? booking.getStatus().name() : null);
        save(stayThreadId(booking.getId()), body, MessageType.SYSTEM, data);
    }

    private void save(Long threadId, String body, MessageType type, Map<String, Object> data) {
        String jsonData;
        try {
            jsonData = objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "Could not create chat notification", e);
        }
        ChatMessage msg = ChatMessage.builder()
            .threadId(threadId)
            .sender(null)
            .body(body)
            .type(type.name().toLowerCase())
            .data(jsonData)
            .createdAt(ManilaTime.now())
            .build();
        msgRepo.save(msg);
    }

    private void saveSystemEvent(Long threadId, String body, Map<String, Object> data) {
        String eventKey = (String) data.get("eventKey");
        if (msgRepo.existsByThreadIdAndTypeAndDataContaining(
                threadId, MessageType.SYSTEM.name().toLowerCase(), "\"eventKey\":\"" + eventKey + "\"")) {
            return;
        }
        save(threadId, body, MessageType.SYSTEM, data);
    }

    private static String fullName(User user) {
        String first = user.getFirstName() != null ? user.getFirstName() : "";
        String last = user.getLastName() != null ? user.getLastName() : "";
        return (first + " " + last).trim();
    }
}