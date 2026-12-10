package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.exception.InsufficientGigCoinsException;
import com.kanto_jobs.kanto_jobs.repository.StayBookingRepository;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StayLifecycleServiceTest {
    private final StayBookingRepository bookingRepo = mock(StayBookingRepository.class);
    private final UserRepository userRepo = mock(UserRepository.class);
    private final GigCoinLedgerService ledger = mock(GigCoinLedgerService.class);
    private final ChatNotificationService chat = mock(ChatNotificationService.class);
    private final StayLifecycleService service = new StayLifecycleService(bookingRepo, userRepo, ledger, chat);

    private static final LocalDate TODAY = ManilaTime.today();
    private final User owner = User.builder().id(7L).firstName("Olive").build();
    private final User guest = User.builder().id(8L).firstName("Gina").build();
    private final User stranger = User.builder().id(9L).build();
    private Property property;
    private StayBooking booking;

    @BeforeEach
    void setUp() {
        property = Property.builder().id(3L).owner(owner).name("Villa").completionGigCoinsDeduction(10)
                .ownerCancellationCount(0).build();
        booking = StayBooking.builder().id(12L).guest(guest).property(property).status(StayStatus.CONFIRMED)
                .checkIn(TODAY.plusDays(2)).checkOut(TODAY.plusDays(5)).build();
        when(bookingRepo.findByIdForUpdate(12L)).thenReturn(Optional.of(booking));
        when(userRepo.findByIdForUpdate(7L)).thenReturn(Optional.of(owner));
        when(bookingRepo.save(any(StayBooking.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static void assertStatus(HttpStatus expected, Runnable call) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, call::run);
        assertEquals(expected, ex.getStatusCode());
    }

    @Test
    void guestCancelsBeforeCheckInAndFreesTheRooms() {
        service.cancelByGuest(guest, 12L);

        assertEquals(StayStatus.CANCELLED, booking.getStatus());
        assertNotNull(booking.getCancelledAt());
        assertSame(guest, booking.getCancelledBy());
        verify(chat).postStayNotice(eq(booking), contains("cancelled"));
        verify(ledger, never()).debitUser(any(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void guestCannotCancelOnOrAfterCheckInOrWhenCheckedIn() {
        booking.setCheckIn(TODAY);
        assertStatus(HttpStatus.CONFLICT, () -> service.cancelByGuest(guest, 12L));

        booking.setCheckIn(TODAY.plusDays(2));
        booking.setStatus(StayStatus.CHECKED_IN);
        assertStatus(HttpStatus.CONFLICT, () -> service.cancelByGuest(guest, 12L));
    }

    @Test
    void ownerCancelNeedsAReasonAndCountsAgainstTheProperty() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.cancelByOwner(owner, 12L, " "));
        verify(bookingRepo, never()).save(any());

        service.cancelByOwner(owner, 12L, "Flooding");
        assertEquals(StayStatus.CANCELLED, booking.getStatus());
        assertEquals("Flooding", booking.getCancelReason());
        assertEquals(1, property.getOwnerCancellationCount());
        verify(chat).postStayNotice(eq(booking), contains("Flooding"));
    }

    @Test
    void thirdUserCannotAct() {
        assertStatus(HttpStatus.FORBIDDEN, () -> service.cancelByGuest(stranger, 12L));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.checkIn(stranger, 12L));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.complete(stranger, 12L));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.noShow(stranger, 12L));
    }

    @Test
    void checkInNeedsTheCheckInDate() {
        assertStatus(HttpStatus.CONFLICT, () -> service.checkIn(owner, 12L));

        booking.setCheckIn(TODAY);
        service.checkIn(owner, 12L);
        assertEquals(StayStatus.CHECKED_IN, booking.getStatus());
    }

    @Test
    void completeNeedsTheCheckOutDateAndChargesTheFee() {
        booking.setStatus(StayStatus.CHECKED_IN);
        booking.setCheckIn(TODAY.minusDays(3));
        booking.setCheckOut(TODAY.plusDays(1));
        assertStatus(HttpStatus.CONFLICT, () -> service.complete(owner, 12L));
        verify(ledger, never()).debitUser(any(), anyInt(), any(), any(), any(), any());

        booking.setCheckOut(TODAY);
        service.complete(owner, 12L);
        assertEquals(StayStatus.COMPLETED, booking.getStatus());
        assertNotNull(booking.getCompletedAt());
        verify(ledger).debitUser(eq(owner), eq(10), eq(TransactionType.COMPLETION_DEDUCTION_STAY), anyString(), isNull(), eq("system"));
    }

    @Test
    void doubleCompletionChargesOnce() {
        booking.setStatus(StayStatus.CHECKED_IN);
        booking.setCheckIn(TODAY.minusDays(3));
        booking.setCheckOut(TODAY);

        service.complete(owner, 12L);
        service.complete(owner, 12L);
        when(bookingRepo.findDueForAutoComplete(any())).thenReturn(List.of(booking));
        assertTrue(service.autoCompleteDue() >= 0);

        verify(ledger, times(1)).debitUser(any(), anyInt(), any(), any(), any(), any());
        assertEquals(StayStatus.COMPLETED, booking.getStatus());
    }

    @Test
    void shortBalanceTakesWhatIsThereAndStillCompletes() {
        booking.setStatus(StayStatus.CHECKED_IN);
        booking.setCheckIn(TODAY.minusDays(3));
        booking.setCheckOut(TODAY);
        when(ledger.debitUser(eq(owner), eq(10), eq(TransactionType.COMPLETION_DEDUCTION_STAY), anyString(), isNull(), eq("system")))
                .thenThrow(new InsufficientGigCoinsException(3, 10));

        service.complete(owner, 12L);

        assertEquals(StayStatus.COMPLETED, booking.getStatus());
        verify(ledger).debitUser(eq(owner), eq(3), eq(TransactionType.COMPLETION_DEDUCTION_STAY), anyString(), isNull(), eq("system"));
    }

    @Test
    void zeroFeeAndNoShowChargeNothing() {
        property.setCompletionGigCoinsDeduction(0);
        booking.setCheckIn(TODAY);
        service.noShow(owner, 12L);

        assertEquals(StayStatus.NO_SHOW, booking.getStatus());
        verify(ledger, never()).debitUser(any(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void autoCompleteCompletesDueStaysAndChargesOnce() {
        booking.setStatus(StayStatus.CHECKED_IN);
        booking.setCheckOut(TODAY.minusDays(4));
        when(bookingRepo.findDueForAutoComplete(TODAY.minusDays(3))).thenReturn(List.of(booking));

        assertEquals(1, service.autoCompleteDue());

        assertEquals(StayStatus.COMPLETED, booking.getStatus());
        verify(ledger).debitUser(eq(owner), eq(10), eq(TransactionType.COMPLETION_DEDUCTION_STAY), anyString(), isNull(), eq("system"));
        verify(chat).postStayNotice(eq(booking), contains("automatically"));
    }

    @Test
    void adminCancellationOnlyTouchesUpcomingConfirmedStays() {
        StayBooking first = StayBooking.builder().id(20L).guest(guest).property(property)
                .status(StayStatus.CONFIRMED).checkIn(TODAY.plusDays(1)).build();
        when(bookingRepo.findFutureConfirmedByPropertyId(3L, TODAY)).thenReturn(List.of(first));

        assertEquals(1, service.cancelFutureForProperty(property, "Property was deactivated by an admin"));

        assertEquals(StayStatus.CANCELLED, first.getStatus());
        assertNull(first.getCancelledBy());
        assertNotNull(first.getCancelledAt());
        verify(chat).postStayNotice(eq(first), contains("admin"));
    }
}
