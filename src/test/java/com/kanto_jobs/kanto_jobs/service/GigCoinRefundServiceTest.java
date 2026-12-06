package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.Report;
import com.kanto_jobs.kanto_jobs.domain.ReportStatus;
import com.kanto_jobs.kanto_jobs.domain.TransactionType;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.AppealRepository;
import com.kanto_jobs.kanto_jobs.repository.ApplicationRepository;
import com.kanto_jobs.kanto_jobs.repository.ChatMessageRepository;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import com.kanto_jobs.kanto_jobs.repository.ReportRepository;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GigCoinRefundServiceTest {

    @Mock ReportRepository reportRepo;
    @Mock AppealRepository appealRepo;
    @Mock UserRepository userRepo;
    @Mock JobPostRepository jobRepo;
    @Mock ApplicationRepository applicationRepo;
    @Mock ChatMessageRepository chatMessageRepo;
    @Mock GigCoinLedgerService ledger;
    @InjectMocks GigCoinRefundService service;

    @Test
    void alreadyRefundedReportIsNotPaidAgain() {
        Report report = Report.builder().id(7L).refunded(true).status(ReportStatus.REFUNDED).build();
        when(reportRepo.findByIdForUpdate(7L)).thenReturn(Optional.of(report));

        service.refund(report);

        verifyNoInteractions(ledger);
        verify(reportRepo, never()).save(any());
    }

    @Test
    void firstRefundCreditsTheReporterOnce() {
        User reporter = User.builder().id(3L).firstName("Re").lastName("Porter").gigCoins(0).build();
        Report report = Report.builder().id(8L).reporter(reporter).refunded(false)
            .status(ReportStatus.PENDING).build();
        when(reportRepo.findByIdForUpdate(8L)).thenReturn(Optional.of(report));
        when(userRepo.findByIdForUpdate(3L)).thenReturn(Optional.of(reporter));

        service.refund(report);
        service.refund(report);

        verify(ledger, org.mockito.Mockito.times(1)).creditUser(eq(reporter), eq(1),
            eq(TransactionType.REPORT_REFUND), anyString(), any(), anyString());
        assertTrue(report.getRefunded());
    }
}
