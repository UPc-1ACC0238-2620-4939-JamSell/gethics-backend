package com.jamsell.gethics.sanitary.interfaces.rest.resources;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SyncSanitaryEventsResource(
        @NotEmpty @Size(max = 100) List<@Valid SyncSanitaryOperationResource> operations) {
}
