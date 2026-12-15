package com.trustdesk.service;

import com.trustdesk.api.dto.AiTraceResponse;
import com.trustdesk.api.dto.CustomerResponse;
import com.trustdesk.api.dto.KbDocumentResponse;
import com.trustdesk.api.dto.OrderResponse;
import com.trustdesk.api.dto.TicketDraftResponse;
import com.trustdesk.api.dto.TicketSummaryResponse;
import com.trustdesk.api.dto.ToolActionResponse;
import com.trustdesk.domain.AiTrace;
import com.trustdesk.domain.Customer;
import com.trustdesk.domain.KbDocument;
import com.trustdesk.domain.Order;
import com.trustdesk.domain.Ticket;
import com.trustdesk.domain.TicketDraft;
import com.trustdesk.domain.ToolActionRequest;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(customer.getCustomerId(), customer.getName(), customer.getEmail(),
                customer.getTier(), customer.getCountry(), customer.getCreatedAt(),
                customer.isVerified(), customer.getTags());
    }

    public OrderResponse toResponse(Order order) {
        return new OrderResponse(order.getOrderId(), order.getCustomer().getCustomerId(),
                order.getStatus(), order.getPlacedAt(), order.getDeliveredAt(),
                order.getEligibleReturnUntil(), order.getTotal(), order.getCurrency(),
                order.getPaymentStatus(), order.getTrackingNumber(), order.getItems());
    }

    public TicketSummaryResponse toSummary(Ticket ticket) {
        return new TicketSummaryResponse(ticket.getTicketId(), ticket.getCustomer().getCustomerId(),
                ticket.getOrder() == null ? null : ticket.getOrder().getOrderId(),
                ticket.getChannel(), ticket.getSubject(), ticket.getCreatedAt().toString(),
                ticket.getStatus(), ticket.getTriageCategory(), ticket.getPriority(),
                ticket.getSentiment(), ticket.isEscalationFlag(), ticket.getEscalationReason());
    }

    public TicketDraftResponse toResponse(TicketDraft draft) {
        return new TicketDraftResponse(draft.getId(), draft.getReplyText(), draft.getCitedDocIds(),
                draft.getConfidence(), draft.isRefusedOrEscalated(), draft.getCreatedAt());
    }

    public ToolActionResponse toResponse(ToolActionRequest action) {
        return new ToolActionResponse(action.getId(), action.getTool().getToolName(), action.getPayload(),
                action.getStatus(), action.getIdempotencyKey(), action.getRecommendedBy(),
                action.getReviewedBy(), action.getExecutionResult(), action.getCreatedAt(),
                action.getUpdatedAt());
    }

    public AiTraceResponse toResponse(AiTrace trace) {
        return new AiTraceResponse(trace.getId(), trace.getTicket().getTicketId(), trace.getRunType(),
                trace.getRetrievedDocIds(), trace.getToolActions(), trace.getGuardrailResult(),
                trace.getFinalStatus(), trace.getModelUsed(), trace.getLatencyMs(), trace.getCreatedAt());
    }

    public KbDocumentResponse toResponse(KbDocument document) {
        return new KbDocumentResponse(document.getDocId(), document.getTitle(), document.getContent(),
                document.getSourcePath(), document.getMetadata(), document.getCreatedAt(),
                document.getUpdatedAt());
    }
}
