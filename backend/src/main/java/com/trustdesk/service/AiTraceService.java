package com.trustdesk.service;

import com.trustdesk.api.dto.AiTraceResponse;
import com.trustdesk.repository.AiTraceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiTraceService {

    private final AiTraceRepository aiTraceRepository;
    private final DtoMapper dtoMapper;

    public AiTraceService(AiTraceRepository aiTraceRepository, DtoMapper dtoMapper) {
        this.aiTraceRepository = aiTraceRepository;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public Page<AiTraceResponse> list(String ticketId, Pageable pageable) {
        String filter = ticketId == null || ticketId.isBlank() ? null : ticketId.trim();
        return aiTraceRepository.findFiltered(filter, pageable).map(dtoMapper::toResponse);
    }
}
