package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.ReportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatMessageRepository msgRepo;
    private final ApplicationRepository appRepo;
    private final JobPostRepository jobRepo;
    private final ReportRepository reportRepo;
    private final AppealRepository appealRepo;
    private final CurrentUser currentUser;
    private final ReportService reportService;
    private final ObjectMapper objectMapper;
    private final StayBookingRepository stayRepo;
    private final com.kanto_jobs.kanto_jobs.service.ApplicationAccessService accessService;

    @GetMapping("/threads")
    public List<ChatThreadDTO> threads() {
        User u = currentUser.requireNonAdmin();
        List<ChatThreadDTO> threads = new ArrayList<>();
        
        // Application-based threads
        List<Application> applications = appRepo.findByApplicantIdOrJobPosterId(u.getId(), u.getId());
        for (Application a : applications) {
            // Defensive null checks to prevent NPE
            if (a.getJob() == null || a.getApplicant() == null || a.getJob().getPoster() == null) {
                continue;
            }
            JobPost j = a.getJob();
            boolean isParticipant = a.getApplicant().getId().equals(u.getId()) || j.getPoster().getId().equals(u.getId());
            if (!isParticipant) continue;
            if (isScreeningLockedForPoster(j, u)) continue;
            
            User other = a.getApplicant().getId().equals(u.getId()) ? j.getPoster() : a.getApplicant();
            if (other == null) {
                continue;
            }
            ChatMessage last = msgRepo.findTop1ByThreadIdOrderByCreatedAtDescIdDesc(a.getId());
            ChatThreadDTO t = new ChatThreadDTO();
            t.setId(a.getId()); 
            t.setJobId(j.getId()); 
            t.setJobTitle(j.getTitle()); 
            t.setJobStatus(j.getStatus());
            t.setApplicationId(a.getId()); 
            t.setApplicationStatus(a.getStatus()); 
            t.setPosterId(j.getPoster().getId());
            UserSummaryDTO ou = new UserSummaryDTO();
            ou.setId(other.getId()); 
            String firstName = other.getFirstName() != null ? other.getFirstName() : "";
            String lastName = other.getLastName() != null ? other.getLastName() : "";
            ou.setFullName((firstName + " " + lastName).trim());
            ou.setAvatarUrl(other.getProfileImage()); 
            ou.setBarangay(other.getBarangay());
            ou.setCity(other.getCity());
            ou.setPhoneVerified(false); 
            ou.setRatingAverage(other.getRatingAverage() != null ? other.getRatingAverage() : 0.0);
            ou.setRatingCount(other.getRatingCount() != null ? other.getRatingCount() : 0);
            ou.setCompletedGigs(0);
            t.setOtherUser(ou);
            t.setLastMessage(last != null ? last.getBody() : null);
            t.setLastMessageAt(last != null ? last.getCreatedAt() : null);
            t.setUnreadCount((int) msgRepo.countByThreadIdAndReadAtIsNullAndSenderIdNot(a.getId(), u.getId()));
            t.setUpdatedAt(last != null ? last.getCreatedAt() : a.getCreatedAt());
            t.setHasReportNotice(a.getReportId() != null);
            threads.add(t);
        }
        
        // Report/Appeal system threads (negative IDs)
        // Reports where user is reporter or target
        List<Report> userReports = reportRepo.findByReporterIdOrTargetUserId(u.getId(), u.getId());
        
        for (Report r : userReports) {
            if (r.getType() != ReportType.CHAT_REPORT && r.getApplication() != null) {
                // Check if we already have this thread
                boolean exists = threads.stream().anyMatch(t -> t.getId() != null && t.getId().equals(-r.getId()));
                if (!exists) {
                    Application a = r.getApplication();
                    // Defensive null checks
                    if (a.getJob() == null || r.getReporter() == null || r.getTargetUser() == null || a.getJob().getPoster() == null) {
                        continue;
                    }
                    JobPost j = a.getJob();
                    User other = r.getReporter().getId().equals(u.getId()) ? r.getTargetUser() : r.getReporter();
                    if (other == null) {
                        continue;
                    }
                    ChatMessage last = msgRepo.findTop1ByThreadIdOrderByCreatedAtDescIdDesc(-r.getId());
                    ChatThreadDTO t = new ChatThreadDTO();
                    t.setId(-r.getId()); // Negative ID for report threads
                    t.setJobId(j.getId()); 
                    t.setJobTitle(j.getTitle()); 
                    t.setJobStatus(j.getStatus());
                    t.setApplicationId(a.getId()); 
                    t.setApplicationStatus(a.getStatus()); 
                    t.setPosterId(j.getPoster().getId());
                    UserSummaryDTO ou = new UserSummaryDTO();
                    ou.setId(other.getId()); 
                    String firstName = other.getFirstName() != null ? other.getFirstName() : "";
                    String lastName = other.getLastName() != null ? other.getLastName() : "";
                    ou.setFullName((firstName + " " + lastName).trim());
                    ou.setAvatarUrl(other.getProfileImage()); 
                    ou.setBarangay(other.getBarangay());
                    ou.setCity(other.getCity());
                    ou.setPhoneVerified(false); 
                    ou.setRatingAverage(other.getRatingAverage() != null ? other.getRatingAverage() : 0.0);
                    ou.setRatingCount(other.getRatingCount() != null ? other.getRatingCount() : 0);
                    ou.setCompletedGigs(0);
                    t.setOtherUser(ou);
                    t.setLastMessage(last != null ? last.getBody() : null);
                    t.setLastMessageAt(last != null ? last.getCreatedAt() : null);
                    t.setUnreadCount((int) msgRepo.countByThreadIdAndReadAtIsNullAndSenderIdNot(-r.getId(), u.getId()));
                    t.setUpdatedAt(r.getReportedAt());
                    t.setHasReportNotice(true);
                    threads.add(t);
                }
            }
        }
        
        // Stay threads: a booking's own conversation, shown to the guest and the property owner
        // shortcut: only the 100 most recent stays get a thread (last message/unread are still per-thread queries);
        // add paging or a grouped query if a user legitimately has more.
        org.springframework.data.domain.Pageable recent = org.springframework.data.domain.PageRequest.of(0, 100);
        List<StayBooking> stays = new ArrayList<>(stayRepo.findByGuestIdOrderByCheckInDesc(u.getId(), recent));
        stays.addAll(stayRepo.findByPropertyOwnerIdOrderByCheckInDesc(u.getId(), recent));
        stays.sort(java.util.Comparator.comparing(StayBooking::getCheckIn).reversed());
        if (stays.size() > 100) stays = new ArrayList<>(stays.subList(0, 100));
        for (StayBooking b : stays) {
            long threadId = com.kanto_jobs.kanto_jobs.service.ChatNotificationService.stayThreadId(b.getId());
            ChatMessage last = msgRepo.findTop1ByThreadIdOrderByCreatedAtDescIdDesc(threadId);
            ChatThreadDTO t = new ChatThreadDTO();
            t.setId(threadId);
            t.setJobTitle(b.getProperty().getName() + " \u00B7 " + b.getCheckIn() + "\u2013" + b.getCheckOut());
            t.setPosterId(b.getProperty().getOwner().getId());
            User other = b.getGuest().getId().equals(u.getId()) ? b.getProperty().getOwner() : b.getGuest();
            UserSummaryDTO ou = new UserSummaryDTO();
            ou.setId(other.getId());
            String firstName = other.getFirstName() != null ? other.getFirstName() : "";
            String lastName = other.getLastName() != null ? other.getLastName() : "";
            ou.setFullName((firstName + " " + lastName).trim());
            ou.setAvatarUrl(other.getProfileImage());
            ou.setBarangay(other.getBarangay());
            ou.setCity(other.getCity());
            ou.setPhoneVerified(false);
            ou.setRatingAverage(other.getRatingAverage() != null ? other.getRatingAverage() : 0.0);
            ou.setRatingCount(other.getRatingCount() != null ? other.getRatingCount() : 0);
            ou.setCompletedGigs(0);
            t.setOtherUser(ou);
            t.setLastMessage(last != null ? last.getBody() : null);
            t.setLastMessageAt(last != null ? last.getCreatedAt() : null);
            t.setUnreadCount((int) msgRepo.countUnreadForUser(threadId, u.getId()));
            t.setUpdatedAt(last != null ? last.getCreatedAt() : b.getCreatedAt());
            t.setHasReportNotice(false);
            threads.add(t);
        }

        // Gig-level system threads: closed-gig notices for the poster
        for (JobPost j : jobRepo.findByPosterIdAndStatus(u.getId(), JobStatus.CANCELLED)) {
            long threadId = com.kanto_jobs.kanto_jobs.service.ChatNotificationService.gigThreadId(j.getId());
            ChatMessage last = msgRepo.findTop1ByThreadIdOrderByCreatedAtDescIdDesc(threadId);
            if (last == null) continue;
            ChatThreadDTO t = new ChatThreadDTO();
            t.setId(threadId);
            t.setJobId(j.getId());
            t.setJobTitle(j.getTitle());
            t.setJobStatus(j.getStatus());
            t.setPosterId(u.getId());
            UserSummaryDTO ou = new UserSummaryDTO();
            ou.setId(0L);
            ou.setFullName("Kanto-Jobs");
            ou.setPhoneVerified(false);
            ou.setRatingAverage(0.0);
            ou.setRatingCount(0);
            ou.setCompletedGigs(0);
            t.setOtherUser(ou);
            t.setLastMessage(last.getBody());
            t.setLastMessageAt(last.getCreatedAt());
            t.setUnreadCount((int) msgRepo.countByThreadIdAndReadAtIsNullAndSenderIdNot(threadId, u.getId()));
            t.setUpdatedAt(last.getCreatedAt());
            t.setHasReportNotice(true);
            threads.add(t);
        }

        return threads;
    }

    @GetMapping("/threads/{threadId}/messages")
    public List<ChatMessageDTO> messages(@PathVariable Long threadId, @RequestParam(required = false) Long afterId) {
        User user = currentUser.requireNonAdmin();
        Application application = requireParticipant(threadId, user);
        requireScreeningUnlockedForPoster(application, user);
        org.springframework.data.domain.Pageable page = org.springframework.data.domain.PageRequest.of(0, 200);
        List<ChatMessage> list;
        if (afterId != null) {
            list = msgRepo.findByThreadIdAndIdGreaterThanOrderByIdAsc(threadId, afterId, page);
        } else {
            // Newest 200, reversed to chronological order, so long threads open at the latest message.
            list = new java.util.ArrayList<>(msgRepo.findByThreadIdOrderByCreatedAtDescIdDesc(threadId, page));
            java.util.Collections.reverse(list);
        }

        // For report/appeal system threads (negative id), overlay the live dispute/appeal
        // status onto each notification card so the UI reflects the latest admin decision.
        Report liveReport = threadId < 0 ? reportRepo.findById(-threadId).orElse(null) : null;
        Appeal liveAppeal = liveReport != null
            ? appealRepo.findByReportId(liveReport.getId()).orElse(null)
            : null;

        return list.stream().map(m -> {
            ChatMessageDTO d = new ChatMessageDTO();
            d.setId(m.getId()); 
            d.setThreadId(m.getThreadId()); 
            d.setSenderId(m.getSender() != null ? m.getSender().getId() : 0L);
            d.setBody(m.getBody()); 
            d.setCreatedAt(m.getCreatedAt()); 
            d.setReadAt(m.getReadAt()); 
            d.setType(m.getType() != null ? m.getType() : "text");
            d.setData(overlayLiveStatus(m, liveReport, liveAppeal));
            return d;
        }).collect(Collectors.toList());
    }

    private String overlayLiveStatus(ChatMessage m, Report report, Appeal appeal) {
        String type = m.getType() != null ? m.getType() : "text";
        if (report == null || m.getData() == null
                || (!"report".equals(type) && !"appeal".equals(type))) {
            return m.getData();
        }
        try {
            Map<String, Object> data = new LinkedHashMap<>(objectMapper.readValue(m.getData(), MAP_TYPE));
            data.put("status", report.getStatus() != null ? report.getStatus().name() : "PENDING");
            data.put("appealDeadline", report.getAppealDeadline() != null ? report.getAppealDeadline().toString() : null);
            data.put("appealedAt", report.getAppealedAt() != null ? report.getAppealedAt().toString() : null);
            data.put("refunded", report.getRefunded());
            data.put("appealStatus", appeal != null && appeal.getStatus() != null ? appeal.getStatus().name() : null);
            return objectMapper.writeValueAsString(data);
        } catch (Exception ignored) {
            return m.getData();
        }
    }

    private static final com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>> MAP_TYPE =
        new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {};

    @PostMapping("/threads/{threadId}/messages")
    public ChatMessageDTO send(@PathVariable Long threadId,
                               @jakarta.validation.Valid @RequestBody com.kanto_jobs.kanto_jobs.dto.SendMessageRequest body) {
        User u = currentUser.requireNonAdmin();
        if (com.kanto_jobs.kanto_jobs.service.ChatNotificationService.isGigThread(threadId)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "System notifications can't be replied to");
        }
        Application application = requireParticipant(threadId, u);
        requireScreeningUnlockedForPoster(application, u);
        if (application != null && !accessService.canChat(application)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Chat opens once the client screens your application");
        }
        
        ChatMessage m = ChatMessage.builder().threadId(threadId).sender(u).body(body.getBody().trim()).build();
        msgRepo.save(m);
        ChatMessageDTO d = new ChatMessageDTO();
        d.setId(m.getId()); 
        d.setThreadId(m.getThreadId()); 
        d.setSenderId(u.getId());
        d.setBody(m.getBody()); 
        d.setCreatedAt(m.getCreatedAt()); 
        d.setType("text");
        return d;
    }

    @PostMapping("/threads/{threadId}/read")
    public void markAsRead(@PathVariable Long threadId, @RequestBody(required = false) java.util.Map<String, Long> body) {
        User u = currentUser.requireNonAdmin();
        Application application = requireParticipant(threadId, u);
        requireScreeningUnlockedForPoster(application, u);
        Long lastReadId = body != null ? body.get("lastReadId") : null;
        
        if (lastReadId != null) {
            List<ChatMessage> unreadMessages = msgRepo.findByThreadIdAndIdGreaterThan(threadId, 0L)
                .stream()
                .filter(m -> m.getId() <= lastReadId && m.getReadAt() == null
                    && (m.getSender() == null || !m.getSender().getId().equals(u.getId())))
                .toList();
            for (ChatMessage m : unreadMessages) {
                m.setReadAt(ManilaTime.now());
            }
            msgRepo.saveAll(unreadMessages);
        }
    }

    @PostMapping("/threads/{threadId}/report")
    public ReportDTO reportThread(
            @PathVariable Long threadId,
            @Valid @RequestBody CreateChatReportRequest request) {
        return reportService.createChatReport(currentUser.requireNonAdmin(), threadId, request);
    }

    private Application requireParticipant(Long threadId, User user) {
        if (threadId == 0) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Conversation not found");
        }
        if (threadId > 0) {
            Application application = appRepo.findById(threadId).orElseThrow();
            boolean participant = application.getApplicant().getId().equals(user.getId())
                || application.getJob().getPoster().getId().equals(user.getId());
            if (!participant) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Not a participant in this thread");
            }
            return application;
        }
        if (com.kanto_jobs.kanto_jobs.service.ChatNotificationService.isStayThread(threadId)) {
            long bookingId = -threadId - com.kanto_jobs.kanto_jobs.service.ChatNotificationService.STAY_THREAD_BASE;
            StayBooking booking = stayRepo.findById(bookingId).orElseThrow();
            boolean participant = booking.getGuest().getId().equals(user.getId())
                || booking.getProperty().getOwner().getId().equals(user.getId());
            if (!participant) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Not a participant in this thread");
            }
            return null;
        }
        if (com.kanto_jobs.kanto_jobs.service.ChatNotificationService.isGigThread(threadId)) {
            long jobId = -threadId - com.kanto_jobs.kanto_jobs.service.ChatNotificationService.GIG_THREAD_BASE;
            if (!jobRepo.findById(jobId).orElseThrow().getPoster().getId().equals(user.getId())) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Not a participant in this thread");
            }
            return null;
        }
        Report report = reportRepo.findById(-threadId).orElseThrow();
        boolean participant = report.getReporter().getId().equals(user.getId())
            || (report.getTargetUser() != null && report.getTargetUser().getId().equals(user.getId()));
        if (!participant) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Not a participant in this thread");
        }
        return null;
    }

    private boolean isScreeningLockedForPoster(JobPost job, User user) {
        return job.getPoster().getId().equals(user.getId())
            && job.getSourceType() != GigSourceType.SERVICE
            && !Boolean.TRUE.equals(job.getIsScreened());
    }

    private void requireScreeningUnlockedForPoster(Application application, User user) {
        if (application != null && isScreeningLockedForPoster(application.getJob(), user)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Unlock screening before opening applicant chats");
        }
    }
}
