package com.trustdesk.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @Column(name = "ticket_id")
    private String ticketId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(nullable = false)
    private String channel;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(nullable = false)
    private String status;

    @Column(name = "triage_category")
    private String triageCategory;

    @Column
    private String priority;

    @Column
    private String sentiment;

    @Column(name = "escalation_flag", nullable = false)
    private boolean escalationFlag;

    @Column(name = "escalation_reason")
    private String escalationReason;

    protected Ticket() {
    }

    public Ticket(String ticketId, Customer customer, Order order, String channel, String subject,
                  String body, OffsetDateTime createdAt, String status, String triageCategory,
                  String priority, String sentiment, boolean escalationFlag, String escalationReason) {
        this.ticketId = ticketId;
        this.customer = customer;
        this.order = order;
        this.channel = channel;
        this.subject = subject;
        this.body = body;
        this.createdAt = createdAt;
        this.status = status;
        this.triageCategory = triageCategory;
        this.priority = priority;
        this.sentiment = sentiment;
        this.escalationFlag = escalationFlag;
        this.escalationReason = escalationReason;
    }

    public String getTicketId() {
        return ticketId;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Order getOrder() {
        return order;
    }

    public String getChannel() {
        return channel;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public String getStatus() {
        return status;
    }

    public void updateStatus(String status) {
        this.status = status;
    }

    public String getTriageCategory() {
        return triageCategory;
    }

    public String getPriority() {
        return priority;
    }

    public String getSentiment() {
        return sentiment;
    }

    public boolean isEscalationFlag() {
        return escalationFlag;
    }

    public String getEscalationReason() {
        return escalationReason;
    }

    public void applyTriage(String category, String priority, String sentiment,
                            boolean escalationFlag, String escalationReason) {
        this.triageCategory = category;
        this.priority = priority;
        this.sentiment = sentiment;
        this.escalationFlag = escalationFlag;
        this.escalationReason = escalationReason;
    }
}
