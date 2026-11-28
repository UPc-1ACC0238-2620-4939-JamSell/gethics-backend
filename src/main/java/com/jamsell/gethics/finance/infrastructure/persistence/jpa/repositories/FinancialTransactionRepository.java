package com.jamsell.gethics.finance.infrastructure.persistence.jpa.repositories;

import com.jamsell.gethics.finance.domain.model.entities.FinancialTransaction;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Las consultas del resumen/reportes solo devuelven movimientos activos: un movimiento anulado (US-31) "deja de
 * sumar", asi que no cuenta en balances, reportes ni exportaciones.
 */
@Repository
public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, UUID>,
        JpaSpecificationExecutor<FinancialTransaction> {

    @Query("select t from FinancialTransaction t where t.financialManagement.id = :financialManagementId "
            + "and t.isVoided = false order by t.occurredOn desc")
    List<FinancialTransaction> findByFinancialManagementIdOrderByOccurredOnDesc(
            @Param("financialManagementId") UUID financialManagementId);

    @Query("select t from FinancialTransaction t where t.financialManagement.id = :financialManagementId "
            + "and t.isVoided = false and t.occurredOn between :from and :to order by t.occurredOn desc")
    List<FinancialTransaction> findByFinancialManagementIdAndOccurredOnBetweenOrderByOccurredOnDesc(
            @Param("financialManagementId") UUID financialManagementId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
