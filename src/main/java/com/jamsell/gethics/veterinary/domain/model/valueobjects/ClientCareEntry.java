package com.jamsell.gethics.veterinary.domain.model.valueobjects;

import com.jamsell.gethics.veterinary.domain.model.aggregates.CareRecord;

/** Atencion veterinaria junto con el arete del animal atendido, para mostrarla en el historial del cliente. */
public record ClientCareEntry(CareRecord record, String patientTag) {
}
