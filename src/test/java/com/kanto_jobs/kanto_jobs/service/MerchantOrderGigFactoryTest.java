package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MerchantOrderGigFactoryTest {
    private final TricycleDispatchService dispatch = mock(TricycleDispatchService.class);
    private final JobPostRepository jobs = mock(JobPostRepository.class);
    private final MerchantOrderGigFactory factory = new MerchantOrderGigFactory(dispatch, jobs);

    @Test
    void orderBecomesPadeliverGigLinkedToTheOrderAndDispatched() {
        User client = User.builder().id(9L).build();
        Merchant m = Merchant.builder().id(7L).name("Ana Store").lat(15.4).lng(120.5).build();
        MerchantOrder o = MerchantOrder.builder().id(50L).merchant(m).client(client)
            .items(List.of(new OrderItem(11L, "Burger", 2, 100.0, null))).itemSubtotal(200.0).riderFee(50.0)
            .riderFeePaymentMethods(List.of(PaymentMethod.CASH)).barangay("Bamban").city("Tarlac")
            .timing(JobTiming.URGENT).dropoffLat(15.5).dropoffLng(120.6).dropoffLabel("Home").build();
        when(jobs.save(any())).thenAnswer(i -> i.getArgument(0));

        JobPost job = factory.createAndDispatch(o);

        assertEquals(50L, job.getMerchantOrderId());
        assertEquals(TricycleMode.PADELIVER, job.getTricycleMode());
        assertEquals(GigSourceType.MERCHANT, job.getSourceType());
        assertEquals(7L, job.getTargetProviderId());
        assertSame(client, job.getPoster());
        assertEquals(50.0, job.getAmount());
        assertEquals(200.0, job.getItemSubtotal());
        assertEquals(0, job.getGigPostCost());
        assertEquals(15.4, job.getPickupLat());
        verify(dispatch).start(job);
    }
}
