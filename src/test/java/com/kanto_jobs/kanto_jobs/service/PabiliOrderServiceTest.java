package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PabiliOrderServiceTest {
    private final PabiliOrderRepository repo = mock(PabiliOrderRepository.class);
    private final MerchantOrderRepository merchantRepo = mock(MerchantOrderRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final SystemSettingsService settings = mock(SystemSettingsService.class);
    private final DeliveryFeeCalculator calculator = mock(DeliveryFeeCalculator.class);
    private final PartnerRiderService riders = mock(PartnerRiderService.class);
    private final CodPolicy codPolicy = mock(CodPolicy.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final RiderDispatchNotifier dispatch = mock(RiderDispatchNotifier.class);
    private final PabiliOrderService service = new PabiliOrderService(repo, merchantRepo, currentUser, settings,
        calculator, riders, codPolicy, notifications, dispatch);

    private final User client = User.builder().id(9L).role(Role.USER).firstName("Cy").lastName("Client").build();
    private final User riderUser = User.builder().id(31L).role(Role.USER).firstName("Rey").build();
    private final PartnerRider rider = PartnerRider.builder().id(3L).user(riderUser).vehicleType(RiderVehicleType.MOTORCYCLE)
        .gcashAccountName("Rey R").gcashNumber("0917").gcashQrUrl("qr").build();
    private final PabiliOrder order = PabiliOrder.builder().id(60L).client(client).estimatedBudget(500.0).deliveryFee(49)
        .paymentMethod(RiderPaymentMethod.COD).build();

    @BeforeEach
    void setUp() {
        com.kanto_jobs.kanto_jobs.common.UploadUrl.configure("cloudinary://k:s@c");
        when(settings.getOrCreate()).thenReturn(SystemSettings.builder().build());
        when(repo.save(any(PabiliOrder.class))).thenAnswer(i -> i.getArgument(0));
    }

    private void as(User u) { when(currentUser.requireNonAdmin()).thenReturn(u); when(currentUser.get()).thenReturn(u); }

    private PabiliOrder stored(PabiliOrderStatus st) {
        order.setStatus(st);
        when(repo.findByIdForUpdate(60L)).thenReturn(Optional.of(order));
        when(repo.findById(60L)).thenReturn(Optional.of(order));
        return order;
    }

    private void asRider() {
        order.setRider(rider);
        when(riders.requireActiveRider(riderUser)).thenReturn(rider);
        as(riderUser);
    }

    private ResponseStatusException fail(org.junit.jupiter.api.function.Executable e) {
        return assertThrows(ResponseStatusException.class, e);
    }

    // ---- place ----

    private CreatePabiliOrderRequest placeReq(List<String> items, RiderPaymentMethod pm) {
        CreatePabiliOrderRequest r = new CreatePabiliOrderRequest();
        r.setItems(items);
        r.setEstimatedBudget(500.0);
        r.setPickup(new PinDTO(14.5, 121.0, "Mercury Drug"));
        r.setDropoff(new PinDTO(14.6, 121.0, "Home"));
        r.setBarangay("Poblacion");
        r.setCity("Town");
        r.setPaymentMethod(pm);
        return r;
    }

    private void placeSetup() {
        as(client);
        when(riders.hasCoverage(14.5, 121.0)).thenReturn(true);
        when(calculator.quote(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
            .thenReturn(DeliveryQuoteDTO.builder().distanceKm(1.2).distanceEstimated(true).deliveryFee(39).build());
    }

    @Test
    void placeWithEmptyItemsIs400() {
        placeSetup();
        assertEquals(400, fail(() -> service.place(placeReq(List.of(), RiderPaymentMethod.ONLINE_PAYMENT))).getStatusCode().value());
        assertEquals(400, fail(() -> service.place(placeReq(List.of("  "), RiderPaymentMethod.ONLINE_PAYMENT))).getStatusCode().value());
    }

    @Test
    void placeFreezesQuoteAndSearchesImmediately() {
        placeSetup();
        PabiliOrderDTO dto = service.place(placeReq(List.of("Biogesic"), RiderPaymentMethod.ONLINE_PAYMENT));
        assertEquals(PabiliOrderStatus.SEARCHING_RIDER, dto.getStatus());
        assertEquals(539.0, dto.getTotalPayable());
        assertTrue(dto.getDistanceEstimated());
        assertNotNull(dto.getSearchStartedAt());
    }

    @Test
    void placeCodChecksPolicyOnBudgetPlusFee() {
        placeSetup();
        service.place(placeReq(List.of("Biogesic"), RiderPaymentMethod.COD));
        verify(codPolicy).requireAllowed(client, 539.0);
    }

    @Test
    void placeWithoutCoverageIs409() {
        placeSetup();
        when(riders.hasCoverage(14.5, 121.0)).thenReturn(false);
        ResponseStatusException e = fail(() -> service.place(placeReq(List.of("x"), RiderPaymentMethod.ONLINE_PAYMENT)));
        assertEquals("No riders serve this area yet", e.getReason());
    }

    // ---- accept ----

    @Test
    void acceptCodGoesStraightToBuying() {
        stored(PabiliOrderStatus.SEARCHING_RIDER);
        order.setRider(null);
        when(riders.requireActiveRider(riderUser)).thenReturn(rider);
        as(riderUser);
        var next = org.mockito.ArgumentCaptor.forClass(PabiliOrderStatus.class);
        var deadline = org.mockito.ArgumentCaptor.forClass(java.time.LocalDateTime.class);
        when(repo.claim(eq(60L), eq(rider), next.capture(), deadline.capture(), any())).thenReturn(1);
        service.accept(60L);
        assertEquals(PabiliOrderStatus.BUYING, next.getValue());
        assertNull(deadline.getValue());
    }

    @Test
    void acceptOnlineGoesToPendingPaymentAndLoserGets409() {
        stored(PabiliOrderStatus.SEARCHING_RIDER);
        order.setPaymentMethod(RiderPaymentMethod.ONLINE_PAYMENT);
        when(riders.requireActiveRider(riderUser)).thenReturn(rider);
        as(riderUser);
        var next = org.mockito.ArgumentCaptor.forClass(PabiliOrderStatus.class);
        when(repo.claim(eq(60L), eq(rider), next.capture(), any(), any())).thenReturn(0);
        ResponseStatusException e = fail(() -> service.accept(60L));
        assertEquals("Another rider took this", e.getReason());
        assertEquals(PabiliOrderStatus.PENDING_PAYMENT, next.getValue());
    }

    @Test
    void riderHoldingADeliveryCannotAcceptAPabili() {
        stored(PabiliOrderStatus.SEARCHING_RIDER);
        when(riders.requireActiveRider(riderUser)).thenReturn(rider);
        as(riderUser);
        when(merchantRepo.countActiveForRider(3L)).thenReturn(1L);
        assertEquals(409, fail(() -> service.accept(60L)).getStatusCode().value());
        verify(repo, never()).claim(any(), any(), any(), any(), any());
    }

    // ---- payment ----

    private SubmitPaymentRequest pay() {
        SubmitPaymentRequest r = new SubmitPaymentRequest();
        r.setReferenceNumber("123");
        r.setProofUrl("https://res.cloudinary.com/c/proof.jpg");
        return r;
    }

    @Test
    void submitPaymentOnASearchingOrderIs409() {
        stored(PabiliOrderStatus.SEARCHING_RIDER);
        as(client);
        assertEquals(409, fail(() -> service.submitPayment(60L, pay())).getStatusCode().value());
        assertNull(order.getProofUrl());
    }

    @Test
    void paymentThenConfirmMovesToBuying() {
        stored(PabiliOrderStatus.PENDING_PAYMENT);
        order.setPaymentMethod(RiderPaymentMethod.ONLINE_PAYMENT);
        order.setRider(rider);
        order.setPaymentDeadline(ManilaTime.now().plusMinutes(5));
        as(client);
        service.submitPayment(60L, pay());
        asRider();
        assertEquals(PabiliOrderStatus.BUYING, service.confirmPayment(60L).getStatus());
    }

    @Test
    void confirmPaymentWithoutSubmissionIs409() {
        stored(PabiliOrderStatus.PENDING_PAYMENT);
        asRider();
        assertEquals(409, fail(() -> service.confirmPayment(60L)).getStatusCode().value());
    }

    @Test
    void secondNotReceivedCancelsAndFlags() {
        stored(PabiliOrderStatus.PENDING_PAYMENT);
        order.setPaymentSubmittedAt(ManilaTime.now());
        asRider();
        service.notReceived(60L);
        assertEquals(PabiliOrderStatus.PENDING_PAYMENT, order.getStatus());
        order.setPaymentSubmittedAt(ManilaTime.now());
        service.notReceived(60L);
        assertEquals(PabiliOrderStatus.CANCELLED, order.getStatus());
        assertEquals("PAYMENT_DISPUTE", order.getFlagReason());
    }

    @Test
    void dropAfterPaymentIs409() {
        stored(PabiliOrderStatus.PENDING_PAYMENT);
        order.setPaymentSubmittedAt(ManilaTime.now());
        asRider();
        assertEquals(409, fail(() -> service.drop(60L)).getStatusCode().value());
    }

    @Test
    void clientCannotCancelAfterPaying() {
        stored(PabiliOrderStatus.PENDING_PAYMENT);
        order.setPaymentSubmittedAt(ManilaTime.now());
        as(client);
        assertEquals(409, fail(() -> service.cancelByClient(60L)).getStatusCode().value());
    }

    // ---- receipt / delivered ----

    private PabiliReceiptRequest receipt(String url, double total) {
        PabiliReceiptRequest r = new PabiliReceiptRequest();
        r.setReceiptUrl(url);
        r.setActualItemTotal(total);
        return r;
    }

    private static final String PHOTO = "https://res.cloudinary.com/c/receipt.jpg";

    @Test
    void receiptWithoutPhotoIs400() {
        stored(PabiliOrderStatus.BUYING);
        asRider();
        assertEquals(400, fail(() -> service.receipt(60L, receipt(null, 300))).getStatusCode().value());
        assertEquals(PabiliOrderStatus.BUYING, order.getStatus());
    }

    @Test
    void codReceiptOverTheCapIs400() {
        stored(PabiliOrderStatus.BUYING);
        order.setDeliveryFee(49);
        asRider();
        ResponseStatusException e = fail(() -> service.receipt(60L, receipt(PHOTO, 980)));
        assertEquals(400, e.getStatusCode().value());
        assertEquals("COD is available for orders up to ₱1,000", e.getReason());
        assertDoesNotThrow(() -> service.receipt(60L, receipt(PHOTO, 951)));
    }

    @Test
    void onlineReceiptOverBudgetIsAllowedAndShowsExtraDue() {
        stored(PabiliOrderStatus.BUYING);
        order.setPaymentMethod(RiderPaymentMethod.ONLINE_PAYMENT);
        asRider();
        PabiliOrderDTO dto = service.receipt(60L, receipt(PHOTO, 620));
        assertEquals(PabiliOrderStatus.DELIVERING, dto.getStatus());
        assertEquals(120.0, dto.getExtraDue());
        assertEquals(0.0, dto.getChangeDue());
    }

    @Test
    void underBudgetShowsChangeDue() {
        stored(PabiliOrderStatus.BUYING);
        order.setPaymentMethod(RiderPaymentMethod.ONLINE_PAYMENT);
        asRider();
        PabiliOrderDTO dto = service.receipt(60L, receipt(PHOTO, 420));
        assertEquals(80.0, dto.getChangeDue());
        assertEquals(0.0, dto.getExtraDue());
    }

    @Test
    void deliveredOnlyFromDelivering() {
        stored(PabiliOrderStatus.BUYING);
        asRider();
        assertEquals(409, fail(() -> service.delivered(60L)).getStatusCode().value());
        order.setStatus(PabiliOrderStatus.DELIVERING);
        assertEquals(PabiliOrderStatus.DELIVERED, service.delivered(60L).getStatus());
        assertNotNull(order.getDeliveredAt());
    }

    @Test
    void receiptByAnotherRiderIs403() {
        stored(PabiliOrderStatus.BUYING);
        order.setRider(PartnerRider.builder().id(4L).user(User.builder().id(32L).build()).build());
        when(riders.requireActiveRider(riderUser)).thenReturn(rider);
        as(riderUser);
        assertEquals(403, fail(() -> service.receipt(60L, receipt(PHOTO, 300))).getStatusCode().value());
    }

    // ---- view / release ----

    @Test
    void gcashShownOnlyToClientWhilePending_andStrangerGets404() {
        stored(PabiliOrderStatus.PENDING_PAYMENT);
        order.setRider(rider);
        as(client);
        assertEquals("0917", service.get(60L).getRider().gcashNumber());
        as(riderUser);
        assertNull(service.get(60L).getRider().gcashNumber());
        as(User.builder().id(77L).role(Role.USER).build());
        assertEquals(404, fail(() -> service.get(60L)).getStatusCode().value());
    }

    @Test
    void releaserReturnsUnpaidPabiliToSearchAndItsQueryIsRowLocked() throws Exception {
        var lock = PabiliOrderRepository.class.getMethod("findByRiderIdAndStatusAndPaymentSubmittedAtIsNull",
            Long.class, PabiliOrderStatus.class).getAnnotation(org.springframework.data.jpa.repository.Lock.class);
        assertEquals(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE, lock.value());
        order.setStatus(PabiliOrderStatus.PENDING_PAYMENT);
        order.setRider(rider);
        when(repo.findByRiderIdAndStatusAndPaymentSubmittedAtIsNull(3L, PabiliOrderStatus.PENDING_PAYMENT))
            .thenReturn(List.of(order));
        new MerchantOrderRiderReleaser(merchantRepo, repo, dispatch).releasePrePayment(3L);
        assertEquals(PabiliOrderStatus.SEARCHING_RIDER, order.getStatus());
        assertNull(order.getRider());
    }

    // ---- dispatch + rider location privacy ----

    @Test
    void placePushesToNearbyRiders() {
        placeSetup();
        service.place(placeReq(List.of("Biogesic"), RiderPaymentMethod.ONLINE_PAYMENT));
        verify(dispatch).dispatch(any(PabiliOrder.class));
    }

    @Test
    void placeIs403WhenRidersAreOff() {
        placeSetup();
        when(settings.getOrCreate()).thenReturn(SystemSettings.builder().ridersEnabled(false).build());
        ResponseStatusException e = fail(() -> service.place(placeReq(List.of("Biogesic"), RiderPaymentMethod.ONLINE_PAYMENT)));
        assertEquals(403, e.getStatusCode().value());
        assertEquals("Partner Riders are not available right now", e.getReason());
    }

    @Test
    void dropPushesTheReleasedOrderAgainAndResetsTheRing() {
        stored(PabiliOrderStatus.PENDING_PAYMENT);
        order.setRingWidenedAt(ManilaTime.now());
        asRider();
        service.drop(60L);
        assertNull(order.getRingWidenedAt());
        verify(dispatch).dispatch(order);
    }

    @Test
    void riderLocationVisibleOnlyToClientWhileActive() {
        rider.setLastLat(14.51);
        rider.setLastLng(121.01);
        order.setRider(rider);
        User stranger = User.builder().id(77L).role(Role.USER).build();
        for (PabiliOrderStatus st : List.of(PabiliOrderStatus.PENDING_PAYMENT, PabiliOrderStatus.BUYING, PabiliOrderStatus.DELIVERING)) {
            order.setStatus(st);
            assertNotNull(service.toDto(order, client).getRiderLocation(), st.name());
            assertNull(service.toDto(order, stranger).getRiderLocation(), st.name());
            assertNull(service.toDto(order, riderUser).getRiderLocation(), st.name());
        }
        for (PabiliOrderStatus st : List.of(PabiliOrderStatus.DELIVERED, PabiliOrderStatus.CANCELLED,
                PabiliOrderStatus.EXPIRED, PabiliOrderStatus.SEARCHING_RIDER)) {
            order.setStatus(st);
            assertNull(service.toDto(order, client).getRiderLocation(), st.name());
        }
    }

    @Test
    void canReportRiderOnlyOnceClientPaidOrOrderIsCod() {
        order.setPaymentMethod(RiderPaymentMethod.ONLINE_PAYMENT);
        assertFalse(service.toDto(order, client).getCanReportRider());
        order.setPaymentSubmittedAt(com.kanto_jobs.kanto_jobs.common.ManilaTime.now());
        assertTrue(service.toDto(order, client).getCanReportRider());
        order.setPaymentSubmittedAt(null);
        order.setPaymentMethod(RiderPaymentMethod.COD);
        assertTrue(service.toDto(order, client).getCanReportRider());
    }
}
