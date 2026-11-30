package com.jamsell.gethics.finance.application.internal.queryservices;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jamsell.gethics.finance.domain.model.aggregates.FinancialManagement;
import com.jamsell.gethics.finance.domain.model.queries.GetFinancialSummaryByOwnerQuery;
import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionStatus;
import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionType;
import com.jamsell.gethics.finance.infrastructure.persistence.jpa.repositories.FinancialManagementRepository;
import com.jamsell.gethics.finance.infrastructure.persistence.jpa.repositories.FinancialTransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

class FinancialManagementQueryServiceImplTest {

    private final FinancialManagementRepository financialManagementRepository =
            mock(FinancialManagementRepository.class);
    private final FinancialTransactionRepository financialTransactionRepository =
            mock(FinancialTransactionRepository.class);
    private final FinancialManagementQueryServiceImpl service = new FinancialManagementQueryServiceImpl(
            financialManagementRepository, financialTransactionRepository);

    private final UUID ownerId = UUID.randomUUID();

    @Test
    void returnsZeroSummaryWithMessageWhenOwnerHasNoFinancialManagement() {
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.empty());

        var summary = service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, null, null));

        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalIncome()));
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalExpense()));
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.netBalance()));
        assertFalse(summary.hasMovements());
    }

    @Test
    void returnsAllTimeTotalsWhenNoPeriodIsGiven() {
        var financialManagement = new FinancialManagement(ownerId);
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.of(financialManagement));
        var income = financialManagement.register(FinancialTransactionType.INCOME, new BigDecimal("200.00"),
                "Cattle sale", LocalDate.of(2026, 9, 1), null);
        var expense = financialManagement.register(FinancialTransactionType.EXPENSE, new BigDecimal("50.00"),
                "Feed", LocalDate.of(2026, 9, 10), null);
        when(financialTransactionRepository.findByFinancialManagementIdOrderByOccurredOnDesc(
                financialManagement.getId())).thenReturn(List.of(expense, income));

        var summary = service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, null, null));

        assertEquals(0, new BigDecimal("200.00").compareTo(summary.totalIncome()));
        assertEquals(0, new BigDecimal("50.00").compareTo(summary.totalExpense()));
        assertEquals(0, new BigDecimal("150.00").compareTo(summary.netBalance()));
        assertTrue(summary.hasMovements());
    }

    @Test
    void filtersTransactionsByPeriodWhenFromAndToAreGiven() {
        var financialManagement = new FinancialManagement(ownerId);
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.of(financialManagement));
        var from = LocalDate.of(2026, 9, 1);
        var to = LocalDate.of(2026, 9, 30);
        var income = financialManagement.register(FinancialTransactionType.INCOME, new BigDecimal("100.00"),
                "Milk sale", LocalDate.of(2026, 9, 15), null);
        when(financialTransactionRepository.findByFinancialManagementIdAndOccurredOnBetweenOrderByOccurredOnDesc(
                financialManagement.getId(), from, to)).thenReturn(List.of(income));

        var summary = service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, from, to));

        assertEquals(0, new BigDecimal("100.00").compareTo(summary.totalIncome()));
        assertEquals(1, summary.transactions().size());
    }

    @Test
    void periodWithoutMovementsReturnsZeroBalanceAndNoMovements() {
        var financialManagement = new FinancialManagement(ownerId);
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.of(financialManagement));
        var from = LocalDate.of(2026, 1, 1);
        var to = LocalDate.of(2026, 1, 31);
        when(financialTransactionRepository.findByFinancialManagementIdAndOccurredOnBetweenOrderByOccurredOnDesc(
                financialManagement.getId(), from, to)).thenReturn(List.of());

        var summary = service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, from, to));

        assertEquals(0, BigDecimal.ZERO.compareTo(summary.netBalance()));
        assertFalse(summary.hasMovements());
    }

    @Test
    void throwsWhenFromIsAfterTo() {
        var from = LocalDate.of(2026, 9, 30);
        var to = LocalDate.of(2026, 9, 1);

        assertThrows(IllegalArgumentException.class,
                () -> service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, from, to)));
    }

    // ---- US-41: filtro por tipo, estado y rango de fechas -------------------------------------------------

    @Test
    void withoutTypeStatusOrCategoryTheFilteredQueryIsNotUsed() {
        var financialManagement = new FinancialManagement(ownerId);
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.of(financialManagement));
        when(financialTransactionRepository.findByFinancialManagementIdOrderByOccurredOnDesc(
                financialManagement.getId())).thenReturn(List.of());

        service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, null, null));

        verify(financialTransactionRepository, never()).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    void voidedStatusReturnsTheVoidedMovementsAndTheTotalsComeFromThem() {
        var financialManagement = new FinancialManagement(ownerId);
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.of(financialManagement));
        var voided = financialManagement.register(FinancialTransactionType.INCOME, new BigDecimal("100.00"),
                "Milk sale", LocalDate.of(2026, 9, 15), null);
        voided.voidTransaction();
        when(financialTransactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(voided));

        var summary = service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, null, null, null, null,
                FinancialTransactionStatus.VOIDED));

        assertEquals(1, summary.transactions().size());
        assertTrue(summary.transactions().get(0).isVoided());
        assertEquals(0, new BigDecimal("100.00").compareTo(summary.totalIncome()));
        verify(financialTransactionRepository, never()).findByFinancialManagementIdOrderByOccurredOnDesc(any());
    }

    @Test
    void typeStatusAndPeriodTogetherUseTheFilteredQueryAndSumOnlyWhatItReturns() {
        var financialManagement = new FinancialManagement(ownerId);
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.of(financialManagement));
        var expense = financialManagement.register(FinancialTransactionType.EXPENSE, new BigDecimal("50.00"),
                "Feed", LocalDate.of(2026, 9, 10), null);
        when(financialTransactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(expense));

        var summary = service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30), FinancialTransactionType.EXPENSE, null,
                FinancialTransactionStatus.ACTIVE));

        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalIncome()));
        assertEquals(0, new BigDecimal("50.00").compareTo(summary.totalExpense()));
        assertEquals(0, new BigDecimal("-50.00").compareTo(summary.netBalance()));
        assertTrue(summary.hasMovements());
        verify(financialTransactionRepository).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    void aFilterWithoutMatchesReturnsZeroBalanceAndNoMovements() {
        var financialManagement = new FinancialManagement(ownerId);
        when(financialManagementRepository.findByOwnerId(ownerId)).thenReturn(Optional.of(financialManagement));
        when(financialTransactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of());

        var summary = service.handle(new GetFinancialSummaryByOwnerQuery(ownerId, null, null,
                FinancialTransactionType.INCOME, null, FinancialTransactionStatus.VOIDED));

        assertEquals(0, BigDecimal.ZERO.compareTo(summary.netBalance()));
        assertFalse(summary.hasMovements());
    }
}
