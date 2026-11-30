package com.jamsell.gethics.sanitary.domain.model.commands;

import java.util.List;

public record SyncSanitaryEventsCommand(List<SyncSanitaryOperationItem> items) {
}
