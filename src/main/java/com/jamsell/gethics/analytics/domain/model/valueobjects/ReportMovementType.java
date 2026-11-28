package com.jamsell.gethics.analytics.domain.model.valueobjects;

/**
 * US-49: tipo de movimiento financiero por el que se puede filtrar el reporte. Es propio de analytics para no
 * acoplar su dominio al de finance; el adapter de infrastructure/acl lo traduce.
 */
public enum ReportMovementType {
    INCOME,
    EXPENSE
}
