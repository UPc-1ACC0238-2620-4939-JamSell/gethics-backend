package com.jamsell.gethics.veterinary.domain.services;

import com.jamsell.gethics.veterinary.domain.model.queries.GetClientCareHistoryQuery;
import com.jamsell.gethics.veterinary.domain.model.valueobjects.ClientCareEntry;
import java.util.List;

public interface VeterinaryCareQueryService {

    List<ClientCareEntry> handle(GetClientCareHistoryQuery query);
}
