package com.example.agent.payments.agent;

import com.example.agent.payments.domain.Order;
import com.example.agent.payments.domain.RefundResult;

/**
 * Typed state carried through the payment-support agent graph.
 * Every node reads/writes this explicit state object (no untyped bag).
 */
public class RefundAgentState {

    private String requestId;
    private String userMessage;

    // Classification
    private RequestIntent intent;
    private String orderId;

    // Tool results
    private Order order;
    private Boolean refundEligible;
    private String eligibilityReason;

    // Human approval
    private Boolean approved;
    private String reviewer;
    private String approvalNote;

    // Outcome
    private RefundResult refundResult;
    private String response;

    public RefundAgentState() {
    }

    public RefundAgentState(String requestId, String userMessage) {
        this.requestId = requestId;
        this.userMessage = userMessage;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public void setUserMessage(String userMessage) {
        this.userMessage = userMessage;
    }

    public RequestIntent getIntent() {
        return intent;
    }

    public void setIntent(RequestIntent intent) {
        this.intent = intent;
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public Boolean getRefundEligible() {
        return refundEligible;
    }

    public void setRefundEligible(Boolean refundEligible) {
        this.refundEligible = refundEligible;
    }

    public String getEligibilityReason() {
        return eligibilityReason;
    }

    public void setEligibilityReason(String eligibilityReason) {
        this.eligibilityReason = eligibilityReason;
    }

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }

    public String getReviewer() {
        return reviewer;
    }

    public void setReviewer(String reviewer) {
        this.reviewer = reviewer;
    }

    public String getApprovalNote() {
        return approvalNote;
    }

    public void setApprovalNote(String approvalNote) {
        this.approvalNote = approvalNote;
    }

    public RefundResult getRefundResult() {
        return refundResult;
    }

    public void setRefundResult(RefundResult refundResult) {
        this.refundResult = refundResult;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }
}
