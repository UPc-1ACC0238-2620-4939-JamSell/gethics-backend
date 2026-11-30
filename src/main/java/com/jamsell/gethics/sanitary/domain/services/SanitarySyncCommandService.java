package com.jamsell.gethics.sanitary.domain.services;

import com.jamsell.gethics.sanitary.domain.model.commands.SyncSanitaryEventsCommand;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitarySyncOutcome;

import java.util.List;

public interface SanitarySyncCommandService {

    /** US-40: one outcome per item, in the same order. Safe to repeat: a retry never duplicates an event. */
    List<SanitarySyncOutcome> handle(SyncSanitaryEventsCommand command);
}
