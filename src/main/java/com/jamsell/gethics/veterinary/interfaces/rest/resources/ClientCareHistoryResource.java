package com.jamsell.gethics.veterinary.interfaces.rest.resources;

import java.util.List;

/** {@code message} solo trae valor cuando {@code care} esta vacio. */
public record ClientCareHistoryResource(List<ClientCareResource> care, String message) {
}
