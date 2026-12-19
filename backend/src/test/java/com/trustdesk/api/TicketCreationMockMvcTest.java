package com.trustdesk.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.api.dto.TicketSummaryResponse;
import com.trustdesk.service.AiJobService;
import com.trustdesk.service.AiJobWorker;
import com.trustdesk.service.AiSupportOperationsService;
import com.trustdesk.service.TicketCreationService;
import com.trustdesk.service.TicketMessageService;
import com.trustdesk.service.TicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class TicketCreationMockMvcTest {

    private final TicketCreationService creationService = mock(TicketCreationService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new TicketController(
                        mock(TicketService.class), mock(AiSupportOperationsService.class),
                        mock(AiJobService.class), mock(AiJobWorker.class),
                        mock(TicketMessageService.class), creationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void postCreatesTicketAndReturnsCreatedLocation() throws Exception {
        when(creationService.create(any())).thenReturn(new TicketSummaryResponse(
                "tkt_custom_abc123", "cust_1007", null, "web", "New issue",
                "2026-12-17T10:00:00+05:30", "open", null, null, null, false, null));

        mockMvc.perform(post("/api/v1/tickets")
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new com.trustdesk.api.dto.TicketCreateRequest(
                                "cust_1007", null, "Web", "New issue", "Please help."))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/v1/tickets/tkt_custom_abc123")))
                .andExpect(jsonPath("$.ticketId").value("tkt_custom_abc123"))
                .andExpect(jsonPath("$.status").value("open"));
    }

    @Test
    void postRejectsBlankBodyAndReturnsNotFoundForUnknownCustomer() throws Exception {
        mockMvc.perform(post("/api/v1/tickets")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerId":"cust_1007","channel":"email","subject":"Subject","body":" "}
                                """))
                .andExpect(status().isBadRequest());

        when(creationService.create(any()))
                .thenThrow(ApiException.notFound("Customer", "not-found"));
        mockMvc.perform(post("/api/v1/tickets")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerId":"not-found","channel":"email","subject":"Subject","body":"Message"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }
}
