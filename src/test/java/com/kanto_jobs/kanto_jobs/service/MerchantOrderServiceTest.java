package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.CreateMerchantOrderRequest;
import com.kanto_jobs.kanto_jobs.dto.CreateOrderItemRequest;
import com.kanto_jobs.kanto_jobs.dto.MerchantOrderDTO;
import com.kanto_jobs.kanto_jobs.dto.PinDTO;
import com.kanto_jobs.kanto_jobs.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MerchantOrderServiceTest {
    @Mock MerchantOrderRepository orderRepo;
    @Mock MerchantRepository merchantRepo;
    @Mock GigcoinTopupRequestRepository topupRepo;
    @Mock JobPostRepository jobRepo;
    @Mock ReportRepository reportRepo;
    @Mock CurrentUser currentUser;
    @Mock SystemSettingsService settings;
    @Mock TricycleDispatchService dispatchService;
    @Mock MerchantOrderGigFactory gigFactory;
    @Mock ApplicationRepository applicationRepo;
    @Mock JobCompletionService jobCompletionService;
    @Mock NotificationService notifications;
    @Mock org.springframework.context.ApplicationEventPublisher publisher;
    @Mock BlockService blockService;
    @InjectMocks MerchantOrderService service;

    User owner = User.builder().id(5L).gigCoins(100).role(Role.USER).build();
    User client = User.builder().id(9L).role(Role.USER).firstName("Cy").lastName("Client").build();
    Merchant merchant;

    @BeforeEach
    void setUp() {
        com.kanto_jobs.kanto_jobs.common.UploadUrl.configure("cloudinary://k:s@demo"); // static; a Spring-context test may have set another cloud
        merchant = Merchant.builder().id(1L).owner(owner).name("Ana Store").isVerified(true).isActive(true).isOpen(true)
            .lat(15.48).lng(120.59).gcashAccountName("Ana").gcashMobileNumber("0917").gcashQrUrl("https://x/qr")
            .products(new java.util.ArrayList<>()).build();
        merchant.getProducts().add(MerchantProduct.builder().id(11L).merchant(merchant).name("Burger")
            .price(151.83).inStock(true).build());
        lenient().when(settings.isMerchantsEnabled()).thenReturn(true);
        lenient().when(settings.isTricycleEnabled()).thenReturn(true);
        lenient().when(settings.getMinGigRate()).thenReturn(20);
        lenient().when(currentUser.requireNonAdmin()).thenReturn(client);
        lenient().when(currentUser.get()).thenReturn(client);
        lenient().when(merchantRepo.findWithProductsById(1L)).thenReturn(Optional.of(merchant));
        lenient().when(dispatchService.hasCoverage(anyDouble(), anyDouble())).thenReturn(true);
        lenient().when(orderRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(orderRepo.sumOpenFees(1L)).thenReturn(0L);
    }

    private CreateMerchantOrderRequest req() {
        CreateMerchantOrderRequest r = new CreateMerchantOrderRequest();
        r.setMerchantId(1L);
        CreateOrderItemRequest item = new CreateOrderItemRequest();
        item.setProductId(11L);
        item.setQuantity(3); // 3 x 151.83 = 455.49 -> but test wants 455.50 below
        r.setItems(List.of(item));
        r.setAmount(50.0);
        r.setPaymentMethods(List.of(PaymentMethod.CASH));
        r.setBarangay("Bamban");
        r.setCity("Tarlac");
        r.setTiming(JobTiming.URGENT);
        r.setDropoff(new PinDTO(15.49, 120.6, "Home"));
        r.setReferenceNumber("REF-1");
        r.setProofUrl("https://res.cloudinary.com/demo/image/upload/p.png");
        r.setClientGcashNumber("09170000000");
        return r;
    }

    private static void assertStatus(int status, String reason, org.junit.jupiter.api.function.Executable call) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, call);
        assertEquals(status, e.getStatusCode().value());
        if (reason != null) assertEquals(reason, e.getReason());
    }

    private MerchantOrder order(MerchantOrderStatus status) {
        return MerchantOrder.builder().id(50L).merchant(merchant).client(client).status(status)
            .itemSubtotal(455.5).feePercent(10).feeGigCoins(46).referenceNumber("R").build();
    }

    @Test
    void placeSavesPendingPaymentWithFeeSnapshot() {
        merchant.getProducts().get(0).setPrice(151.8333); // 3 x = 455.4999 -> rounds 455.50
        MerchantOrderDTO dto = service.place(req());
        assertEquals(MerchantOrderStatus.PENDING_PAYMENT, dto.getStatus());
        assertEquals(455.5, dto.getItemSubtotal());
        assertEquals(46, dto.getFeeGigCoins());
        assertEquals(10, dto.getFeePercent());
        verify(orderRepo).save(any());
    }

    @Test
    void placeRejectsWhenFeesExceedBalance() {
        when(orderRepo.sumOpenFees(1L)).thenReturn(60L);
        assertStatus(409, "This store can't take orders right now", () -> service.place(req()));
        verify(orderRepo, never()).save(any());
    }

    @Test
    void placeRejectsWhenClientAndOwnerBlocked() {
        when(blockService.isBlocked(9L, 5L)).thenReturn(true);
        assertStatus(403, "You cannot do this with a user you blocked, or who blocked you", () -> service.place(req()));
        verify(orderRepo, never()).save(any());
    }

    @Test
    void placeRejectsMerchantWithoutGcashDetails() {
        merchant.setGcashQrUrl(null);
        assertStatus(409, "This store can't take orders yet", () -> service.place(req()));
        verify(orderRepo, never()).save(any());
    }

    @Test
    void placeRejectsWhenNoTodaCoverage() {
        when(dispatchService.hasCoverage(anyDouble(), anyDouble())).thenReturn(false);
        assertStatus(409, "No TODA serves this area yet", () -> service.place(req()));
    }

    @Test
    void placeRejectsReusedReference() {
        when(orderRepo.existsByReferenceNumberAndStatusNotIn(anyString(), anyCollection())).thenReturn(true);
        assertStatus(409, null, () -> service.place(req()));
        when(orderRepo.existsByReferenceNumberAndStatusNotIn(anyString(), anyCollection())).thenReturn(false);
        when(topupRepo.existsByReferenceNumberAndStatusIn(anyString(), anyList())).thenReturn(true);
        assertStatus(409, null, () -> service.place(req()));
        verify(orderRepo, never()).save(any());
    }

    @Test
    void placeRejectsOwnStore() {
        when(currentUser.requireNonAdmin()).thenReturn(owner);
        assertStatus(400, null, () -> service.place(req()));
    }

    @Test
    void clientCancelInFindingRiderCancelsGigAndOwesRefund() {
        MerchantOrder o = order(MerchantOrderStatus.FINDING_RIDER);
        o.setGigId(70L);
        o.setPaymentReviewedAt(java.time.LocalDateTime.now());
        JobPost gig = JobPost.builder().id(70L).status(JobStatus.OPEN).build();
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        when(jobRepo.findByIdForUpdate(70L)).thenReturn(Optional.of(gig));
        service.cancelByClient(50L);
        assertEquals(JobStatus.CANCELLED, gig.getStatus());
        assertEquals(MerchantOrderStatus.CANCELLED, o.getStatus());
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
    }

    @Test
    void clientCancelAfterRiderHiredIsRejected() {
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(order(MerchantOrderStatus.RIDER_ACCEPTED)));
        assertStatus(409, "A rider is already hired; contact admin", () -> service.cancelByClient(50L));
    }

    @Test
    void clientCancelBeforePaymentConfirmedOwesNothing() {
        MerchantOrder o = order(MerchantOrderStatus.PENDING_PAYMENT);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.cancelByClient(50L);
        assertEquals(MerchantOrderStatus.CANCELLED, o.getStatus());
        assertEquals(OrderRefundStatus.NONE, o.getRefundStatus());
    }

    @Test
    void getHidesMerchantGcashFromClient() {
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        when(orderRepo.findById(50L)).thenReturn(Optional.of(o));
        assertNull(service.get(50L).getMerchantGcashQrUrl());
        when(currentUser.get()).thenReturn(owner);
        assertEquals("https://x/qr", service.get(50L).getMerchantGcashQrUrl());
    }

    // ---- Task 3: admin review ----
    private void asAdmin() {
        when(currentUser.get()).thenReturn(User.builder().id(1L).role(Role.ADMIN).build());
    }

    @Test
    void confirmPaymentSetsAwaitingMerchantWithOneHourDeadline() {
        asAdmin();
        MerchantOrder o = order(MerchantOrderStatus.PENDING_PAYMENT);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.confirmPayment(50L);
        assertEquals(MerchantOrderStatus.AWAITING_MERCHANT, o.getStatus());
        assertEquals(1L, o.getPaymentReviewedBy());
        assertNotNull(o.getPaymentReviewedAt());
        assertTrue(Math.abs(java.time.Duration.between(
            com.kanto_jobs.kanto_jobs.common.ManilaTime.now().plusHours(1), o.getMerchantDeadline()).getSeconds()) < 5);
    }

    @Test
    void confirmPaymentFailsWhenStoreClosedAndLeavesOrderPending() {
        MerchantOrder o = order(MerchantOrderStatus.PENDING_PAYMENT);
        merchant.setIsOpen(false);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        assertStatus(409, "This merchant is currently closed", () -> service.confirmPayment(50L));
        assertEquals(MerchantOrderStatus.PENDING_PAYMENT, o.getStatus());
        assertNull(o.getMerchantDeadline());
        verify(orderRepo, never()).save(any());
    }

    @Test
    void confirmPaymentFailsWhenCoverageLost() {
        MerchantOrder o = order(MerchantOrderStatus.PENDING_PAYMENT);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        when(dispatchService.hasCoverage(anyDouble(), anyDouble())).thenReturn(false);
        assertStatus(409, "No TODA serves this area yet", () -> service.confirmPayment(50L));
        assertEquals(MerchantOrderStatus.PENDING_PAYMENT, o.getStatus());
    }

    @Test
    void rejectPaymentCancelsWithoutRefund() {
        asAdmin();
        MerchantOrder o = order(MerchantOrderStatus.PENDING_PAYMENT);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.rejectPayment(50L, "Blurry proof");
        assertEquals(MerchantOrderStatus.CANCELLED, o.getStatus());
        assertEquals("Blurry proof", o.getAdminNote());
        assertEquals(OrderRefundStatus.NONE, o.getRefundStatus());
    }

    @Test
    void markRefundedRequiresOwed() {
        MerchantOrder o = order(MerchantOrderStatus.CANCELLED);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        assertStatus(409, null, () -> service.markRefunded(50L, "GC-1"));
        o.setRefundStatus(OrderRefundStatus.OWED);
        service.markRefunded(50L, "GC-1");
        assertEquals(OrderRefundStatus.REFUNDED, o.getRefundStatus());
        assertEquals("GC-1", o.getRefundReference());
        assertNotNull(o.getRefundedAt());
    }

    @Test
    void markPaidOutRequiresAwaitingPayout() {
        asAdmin();
        MerchantOrder o = order(MerchantOrderStatus.DELIVERED);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        assertStatus(409, null, () -> service.markPaidOut(50L, "GC-9"));
        o.setPayoutStatus(OrderPayoutStatus.AWAITING_PAYOUT);
        service.markPaidOut(50L, "GC-9");
        assertEquals(OrderPayoutStatus.PAID_TO_MERCHANT, o.getPayoutStatus());
        assertEquals(1L, o.getPaidOutBy());
    }

    @Test
    void markPayoutDueOnlyForExpiredOrders() {
        MerchantOrder o = order(MerchantOrderStatus.EXPIRED);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.markPayoutDue(50L);
        assertEquals(OrderPayoutStatus.AWAITING_PAYOUT, o.getPayoutStatus());
        MerchantOrder live = order(MerchantOrderStatus.PREPARING);
        when(orderRepo.findByIdForUpdate(51L)).thenReturn(Optional.of(live));
        assertStatus(409, null, () -> service.markPayoutDue(51L));
    }

    @Test
    void markRefundOwedOnlyForClosedOrdersWithNoRefund() {
        MerchantOrder o = order(MerchantOrderStatus.EXPIRED);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.markRefundOwed(50L);
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
        assertStatus(409, null, () -> service.markRefundOwed(50L));
    }

    @Test
    void adminQueueRefundsListsOnlyOwed() {
        asAdmin();
        when(orderRepo.findByRefundStatusOrderByUpdatedAtAsc(eq(OrderRefundStatus.OWED), any()))
            .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(order(MerchantOrderStatus.CANCELLED))));
        assertEquals(1, service.adminQueue("refunds", 0, 20).getTotalElements());
        verify(orderRepo, never()).findAll(any(org.springframework.data.domain.Pageable.class));
    }

    // ---- Task 4: merchant side ----
    private void asOwner() { lenient().when(currentUser.requireNonAdmin()).thenReturn(owner); }

    @Test
    void acceptCreatesGigLinksItAndStartsRiderTimer() {
        asOwner();
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        o.setMerchantDeadline(com.kanto_jobs.kanto_jobs.common.ManilaTime.now().plusMinutes(30));
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        when(gigFactory.createAndDispatch(o)).thenReturn(JobPost.builder().id(70L).build());
        service.accept(50L);
        verify(gigFactory, times(1)).createAndDispatch(o);
        assertEquals(70L, o.getGigId());
        assertEquals(MerchantOrderStatus.FINDING_RIDER, o.getStatus());
        assertTrue(Math.abs(java.time.Duration.between(
            com.kanto_jobs.kanto_jobs.common.ManilaTime.now().plusHours(2), o.getRiderDeadline()).getSeconds()) < 5);
    }

    @Test
    void acceptAfterDeadlineIsRejected() {
        asOwner();
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        o.setMerchantDeadline(com.kanto_jobs.kanto_jobs.common.ManilaTime.now().minusMinutes(1));
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        assertStatus(409, "This order has expired", () -> service.accept(50L));
        verify(gigFactory, never()).createAndDispatch(any());
    }

    @Test
    void acceptByNonOwnerIsForbidden() {
        // currentUser.requireNonAdmin() returns the client, not the store owner
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        assertStatus(403, null, () -> service.accept(50L));
    }

    @Test
    void declineOwesRefund() {
        asOwner();
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.decline(50L, "Out of stock");
        assertEquals(MerchantOrderStatus.CANCELLED, o.getStatus());
        assertEquals("Out of stock", o.getDeclineReason());
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
    }

    @Test
    void preparingOnlyFromRiderAccepted() {
        asOwner();
        MerchantOrder o = order(MerchantOrderStatus.FINDING_RIDER);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        assertStatus(409, null, () -> service.markPreparing(50L));
        o.setStatus(MerchantOrderStatus.RIDER_ACCEPTED);
        service.markPreparing(50L);
        assertEquals(MerchantOrderStatus.PREPARING, o.getStatus());
    }

    @Test
    void merchantOrdersExcludesPendingPayment() {
        asOwner();
        when(merchantRepo.findByOwnerId(5L)).thenReturn(Optional.of(merchant));
        when(orderRepo.findByMerchantIdAndStatusNotOrderByCreatedAtDesc(eq(1L), eq(MerchantOrderStatus.PENDING_PAYMENT), any()))
            .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(order(MerchantOrderStatus.AWAITING_MERCHANT))));
        assertEquals(1, service.merchantOrders(0, 20).getTotalElements());
    }

    // ---- Task 5: gig hooks ----
    private MerchantOrder orderWithGig(MerchantOrderStatus st, long gigId) {
        MerchantOrder o = order(st);
        o.setGigId(gigId);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        return o;
    }

    private static JobPost gig(long id) { return JobPost.builder().id(id).merchantOrderId(50L).status(JobStatus.OPEN).build(); }

    @Test
    void riderHiredMovesFindingRiderToRiderAccepted() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        o.setRiderDeadline(com.kanto_jobs.kanto_jobs.common.ManilaTime.now().plusHours(1));
        service.onRiderHired(gig(70L), null);
        assertEquals(MerchantOrderStatus.RIDER_ACCEPTED, o.getStatus());
        assertNull(o.getRiderDeadline());
    }

    @Test
    void hooksAreNoOpForLegacyGigs() {
        service.onRiderHired(JobPost.builder().id(1L).build(), null);
        service.onRiderQuit(JobPost.builder().id(1L).build());
        service.onDispatchExhausted(JobPost.builder().id(1L).build());
        verifyNoInteractions(orderRepo);
    }

    @Test
    void riderQuitBeforeArrivalRedispatchesWithNewGig() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.RIDER_ACCEPTED, 70L);
        when(gigFactory.createAndDispatch(o)).thenReturn(JobPost.builder().id(71L).build());
        service.onRiderQuit(gig(70L));
        verify(gigFactory).createAndDispatch(o);
        assertEquals(71L, o.getGigId());
        assertEquals(MerchantOrderStatus.FINDING_RIDER, o.getStatus());
        assertNotNull(o.getRiderDeadline());
        assertFalse(o.getPreparedBeforeRiderQuit());
    }

    @Test
    void riderQuitAfterPreparingRedispatchesAndMarksPrepared() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.PREPARING, 70L);
        when(gigFactory.createAndDispatch(o)).thenReturn(JobPost.builder().id(71L).build());
        service.onRiderQuit(gig(70L));
        assertEquals(MerchantOrderStatus.FINDING_RIDER, o.getStatus());
        assertEquals(71L, o.getGigId());
        assertTrue(o.getPreparedBeforeRiderQuit());
    }

    @Test
    void riderQuitWithNoCoverageExpiresInsteadOfBlockingTheRider() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.RIDER_ACCEPTED, 70L);
        when(gigFactory.createAndDispatch(o)).thenThrow(new ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT, "No TODA serves this area yet"));
        service.onRiderQuit(gig(70L));
        assertEquals(MerchantOrderStatus.EXPIRED, o.getStatus());
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
    }

    @Test
    void dispatchExhaustedExpiresAndOwesRefund() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        service.onDispatchExhausted(gig(70L));
        assertEquals(MerchantOrderStatus.EXPIRED, o.getStatus());
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
    }

    @Test
    void dispatchExhaustedAfterPreparedLeavesRefundForAdmin() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        o.setPreparedBeforeRiderQuit(true);
        service.onDispatchExhausted(gig(70L));
        assertEquals(MerchantOrderStatus.EXPIRED, o.getStatus());
        assertEquals(OrderRefundStatus.NONE, o.getRefundStatus());
    }

    @Test
    void dispatchExhaustedOnStaleGigIsIgnored() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.FINDING_RIDER, 71L);
        service.onDispatchExhausted(gig(70L));
        assertEquals(MerchantOrderStatus.FINDING_RIDER, o.getStatus());
    }

    @Test
    void clientCancelWhileRiderAppliedButNotHired() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        o.setPaymentReviewedAt(java.time.LocalDateTime.now());
        JobPost g = gig(70L);
        g.setApplicantCount(1);
        when(jobRepo.findByIdForUpdate(70L)).thenReturn(Optional.of(g));
        service.cancelByClient(50L);
        assertEquals(JobStatus.CANCELLED, g.getStatus());
        assertEquals(MerchantOrderStatus.CANCELLED, o.getStatus());
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
    }

    // ---- Task 6 ----
    @Test
    void pickedUpOnlyByHiredRiderFromPreparing() {
        User rider = User.builder().id(40L).build();
        MerchantOrder o = orderWithGig(MerchantOrderStatus.PREPARING, 70L);
        JobPost g = gig(70L);
        g.setAcceptedApplicationId(77L);
        when(jobRepo.findById(70L)).thenReturn(Optional.of(g));
        when(applicationRepo.findById(77L)).thenReturn(Optional.of(Application.builder().id(77L).applicant(rider).build()));
        // client is not the rider
        assertStatus(403, null, () -> service.markPickedUp(50L));
        when(currentUser.requireNonAdmin()).thenReturn(rider);
        service.markPickedUp(50L);
        assertEquals(MerchantOrderStatus.OUT_FOR_DELIVERY, o.getStatus());
        assertNotNull(o.getOutForDeliveryAt());
        o.setStatus(MerchantOrderStatus.RIDER_ACCEPTED);
        assertStatus(409, null, () -> service.markPickedUp(50L));
    }

    @Test
    void deliveredSetsAwaitingPayout() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.OUT_FOR_DELIVERY, 70L);
        service.onDelivered(gig(70L), null);
        assertEquals(MerchantOrderStatus.DELIVERED, o.getStatus());
        assertEquals(OrderPayoutStatus.AWAITING_PAYOUT, o.getPayoutStatus());
    }

    // ---- Task 7 timers ----
    private static java.time.LocalDateTime ago(long minutes) {
        return com.kanto_jobs.kanto_jobs.common.ManilaTime.now().minusMinutes(minutes);
    }

    @Test
    void merchantSilentForAnHourExpiresAndOwesRefund() {
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        o.setMerchantDeadline(ago(1));
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.expireIfMerchantSilent(50L);
        assertEquals(MerchantOrderStatus.EXPIRED, o.getStatus());
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
    }

    @Test
    void merchantAcceptedJustBeforeTimerIsNotExpired() {
        MerchantOrder o = order(MerchantOrderStatus.FINDING_RIDER); // accept won the row lock
        o.setMerchantDeadline(ago(1));
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.expireIfMerchantSilent(50L);
        assertEquals(MerchantOrderStatus.FINDING_RIDER, o.getStatus());
        assertEquals(OrderRefundStatus.NONE, o.getRefundStatus());
    }

    @Test
    void noHireInTwoHoursCancelsGigAndExpires() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        o.setRiderDeadline(ago(1));
        JobPost g = gig(70L);
        when(jobRepo.findByIdForUpdate(70L)).thenReturn(Optional.of(g));
        service.expireIfNoRiderHired(50L);
        assertEquals(JobStatus.CANCELLED, g.getStatus());
        assertEquals(MerchantOrderStatus.EXPIRED, o.getStatus());
        assertEquals(OrderRefundStatus.OWED, o.getRefundStatus());
    }

    @Test
    void outForDelivery24hAutoCompletes() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.OUT_FOR_DELIVERY, 70L);
        o.setOutForDeliveryAt(ago(25 * 60));
        JobPost g = gig(70L);
        when(jobRepo.findByIdForUpdate(70L)).thenReturn(Optional.of(g));
        service.autoCompleteIfStale(50L);
        verify(jobCompletionService).complete(g, null);
    }

    @Test
    void outForDeliveryWithOpenReportIsNotAutoCompleted() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.OUT_FOR_DELIVERY, 70L);
        o.setOutForDeliveryAt(ago(25 * 60));
        when(reportRepo.existsByJobIdAndStatus(70L, ReportStatus.PENDING)).thenReturn(true);
        service.autoCompleteIfStale(50L);
        verify(jobCompletionService, never()).complete(any(), any());
    }

    // ---- Task 9: checks the retired from-merchant tests used to cover ----
    @Test
    void placeRejectsStoreWithoutPin() {
        merchant.setLat(null);
        assertStatus(409, "This store hasn't set its location yet", () -> service.place(req()));
    }

    @Test
    void placeRejectsPastSchedule() {
        CreateMerchantOrderRequest r = req();
        r.setTiming(JobTiming.SCHEDULED);
        r.setScheduledAt(java.time.LocalDateTime.now().minusHours(2));
        assertStatus(400, "Cannot schedule a gig in the past.", () -> service.place(r));
    }

    @Test
    void placeRejectsRiderFeeBelowMinimum() {
        CreateMerchantOrderRequest r = req();
        r.setAmount(0.01);
        assertStatus(400, "The minimum gig rate is 20", () -> service.place(r));
    }

    // ---- Notifications ----
    private void verifyNotified(User to, User actor, NotificationType type, String link, String key) {
        verify(notifications).notify(eq(to), actor == null ? isNull() : eq(actor), eq(type), anyString(), anyString(),
            eq(link), eq(key));
    }

    private void verifyNeverNotified(User to) {
        verify(notifications, never()).notify(eq(to), any(), any(), any(), any(), any(), any());
    }

    @Test
    void placingAnOrderNotifiesTheMerchantOwner() {
        when(orderRepo.save(any())).thenAnswer(i -> { MerchantOrder o = i.getArgument(0); o.setId(50L); return o; });
        service.place(req());
        verifyNotified(owner, client, NotificationType.ORDER, "/merchant-orders", "order-placed:50");
        verifyNeverNotified(client);
    }

    @Test
    void acceptingNotifiesTheClient() {
        asOwner();
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        o.setMerchantDeadline(com.kanto_jobs.kanto_jobs.common.ManilaTime.now().plusMinutes(30));
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        when(gigFactory.createAndDispatch(o)).thenReturn(JobPost.builder().id(70L).build());
        service.accept(50L);
        verifyNotified(client, owner, NotificationType.ORDER, "/orders/50", "order-finding_rider:50");
        verifyNeverNotified(owner);
    }

    @Test
    void decliningNotifiesTheClient() {
        asOwner();
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(order(MerchantOrderStatus.AWAITING_MERCHANT)));
        service.decline(50L, "Out of stock");
        verifyNotified(client, owner, NotificationType.ORDER, "/orders/50", "order-cancelled:50");
        verifyNeverNotified(owner);
    }

    @Test
    void clientCancelNotifiesTheMerchantOwnerNotTheClient() {
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(order(MerchantOrderStatus.AWAITING_MERCHANT)));
        service.cancelByClient(50L);
        verifyNotified(owner, client, NotificationType.ORDER, "/merchant-orders", "order-cancelled:50");
        verifyNeverNotified(client);
    }

    @Test
    void repeatedMerchantSilentTimerNotifiesOnceWithTheSameKey() {
        MerchantOrder o = order(MerchantOrderStatus.AWAITING_MERCHANT);
        o.setMerchantDeadline(ago(1));
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.expireIfMerchantSilent(50L);
        service.expireIfMerchantSilent(50L);
        verify(notifications, times(1)).notify(eq(client), isNull(), eq(NotificationType.ORDER), anyString(), anyString(),
            eq("/orders/50"), eq("order-expired:50"));
        verifyNeverNotified(owner);
    }

    @Test
    void noRiderExpiryNotifiesTheClient() {
        MerchantOrder o = orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        o.setRiderDeadline(ago(1));
        when(jobRepo.findByIdForUpdate(70L)).thenReturn(Optional.of(gig(70L)));
        service.expireIfNoRiderHired(50L);
        verifyNotified(client, null, NotificationType.ORDER, "/orders/50", "order-expired:50");
    }

    @Test
    void riderHiredNotifiesBothSidesKeyedByGig() {
        orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        service.onRiderHired(gig(70L), null);
        verifyNotified(client, null, NotificationType.ORDER, "/orders/50", "order-rider_accepted:50:70");
        verifyNotified(owner, null, NotificationType.ORDER, "/merchant-orders", "order-rider_accepted:50:70");
    }

    @Test
    void clientHiringTheRiderIsTheActorButTheMerchantIsStillNotified() {
        orderWithGig(MerchantOrderStatus.FINDING_RIDER, 70L);
        service.onRiderHired(gig(70L), client);
        verifyNotified(client, client, NotificationType.ORDER, "/orders/50", "order-rider_accepted:50:70");
        verifyNotified(owner, null, NotificationType.ORDER, "/merchant-orders", "order-rider_accepted:50:70");
    }

    @Test
    void clientConfirmingDeliveryIsTheActor() {
        orderWithGig(MerchantOrderStatus.OUT_FOR_DELIVERY, 70L);
        service.onDelivered(gig(70L), client);
        verifyNotified(client, client, NotificationType.ORDER, "/orders/50", "order-delivered:50");
    }

    @Test
    void autoCompletedDeliveryStillNotifiesTheClient() {
        orderWithGig(MerchantOrderStatus.OUT_FOR_DELIVERY, 70L);
        service.onDelivered(gig(70L), null);
        verifyNotified(client, null, NotificationType.ORDER, "/orders/50", "order-delivered:50");
    }

    @Test
    void paymentConfirmAndRejectNotifyTheClient() {
        asAdmin();
        MerchantOrder o = order(MerchantOrderStatus.PENDING_PAYMENT);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.confirmPayment(50L);
        verifyNotified(client, null, NotificationType.ORDER, "/orders/50", "order-awaiting_merchant:50");
        verifyNotified(owner, null, NotificationType.ORDER, "/merchant-orders", "order-awaiting_merchant:50");

        MerchantOrder p = order(MerchantOrderStatus.PENDING_PAYMENT);
        p.setId(51L);
        when(orderRepo.findByIdForUpdate(51L)).thenReturn(Optional.of(p));
        service.rejectPayment(51L, "Blurry proof");
        verifyNotified(client, null, NotificationType.ORDER, "/orders/51", "order-cancelled:51");
    }

    @Test
    void markRefundedNotifiesTheClientWallet() {
        MerchantOrder o = order(MerchantOrderStatus.CANCELLED);
        o.setRefundStatus(OrderRefundStatus.OWED);
        when(orderRepo.findByIdForUpdate(50L)).thenReturn(Optional.of(o));
        service.markRefunded(50L, "GC-1");
        verifyNotified(client, null, NotificationType.WALLET, "/orders/50", "order-refunded:50");
    }

    @Test
    void pickedUpAndDeliveredNotifyTheClient() {
        User rider = User.builder().id(40L).build();
        MerchantOrder o = orderWithGig(MerchantOrderStatus.PREPARING, 70L);
        JobPost g = gig(70L);
        g.setAcceptedApplicationId(77L);
        when(jobRepo.findById(70L)).thenReturn(Optional.of(g));
        when(applicationRepo.findById(77L)).thenReturn(Optional.of(Application.builder().id(77L).applicant(rider).build()));
        when(currentUser.requireNonAdmin()).thenReturn(rider);
        service.markPickedUp(50L);
        verifyNotified(client, rider, NotificationType.ORDER, "/orders/50", "order-out_for_delivery:50");
        service.onDelivered(g, rider); // the hired rider pressed Delivered
        verifyNotified(client, rider, NotificationType.ORDER, "/orders/50", "order-delivered:50");
        verifyNeverNotified(owner);
    }
}
