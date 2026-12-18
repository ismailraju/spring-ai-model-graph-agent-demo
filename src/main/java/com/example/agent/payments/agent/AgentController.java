package com.example.agent.payments.agent;

import com.example.agent.graph.GraphExecution;
import com.example.agent.graph.GraphExecutor;
import com.example.agent.graph.HumanDecision;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/agent/runs")
@Tag(name = "Agent Runs", description = "Start, inspect, and resume payment-support agent graph executions")
public class AgentController {

    private final GraphExecutor<RefundAgentState> executor;

    public AgentController(GraphExecutor<RefundAgentState> executor) {
        this.executor = executor;
    }

    @PostMapping
    @Operation(summary = "Start a new agent run", description = "Runs the graph until completion or until a human-approval interrupt is reached.")
    public ResponseEntity<AgentRunResponse> start(@Valid @RequestBody StartAgentRequest request) {
        RefundAgentState initialState = new RefundAgentState(request.requestId(), request.userMessage());
        GraphExecution<RefundAgentState> execution = executor.start(initialState);
        return ResponseEntity
                .created(URI.create("/api/agent/runs/" + execution.executionId()))
                .body(toResponse(execution));
    }

    @PostMapping("/{executionId}/approval")
    @Operation(summary = "Approve or reject a paused run", description = "Resumes a WAITING_FOR_APPROVAL execution from its checkpoint.")
    public AgentRunResponse approve(@PathVariable String executionId, @Valid @RequestBody ApprovalRequest request) {
        GraphExecution<RefundAgentState> execution = executor.resume(
                executionId,
                new HumanDecision(request.approved(), request.reviewer(), request.note())
        );
        return toResponse(execution);
    }

    @GetMapping("/{executionId}")
    @Operation(summary = "Get run status", description = "Returns the latest checkpointed state for an execution.")
    public AgentRunResponse get(@PathVariable String executionId) {
        return toResponse(executor.get(executionId));
    }

    private AgentRunResponse toResponse(GraphExecution<RefundAgentState> execution) {
        RefundAgentState state = execution.state();
        return new AgentRunResponse(
                execution.executionId(),
                execution.status().name(),
                execution.lastNodeId(),
                execution.pendingPrompt(),
                execution.pendingContext(),
                state.getIntent() == null ? null : state.getIntent().name(),
                state.getOrderId(),
                state.getRefundEligible(),
                state.getApproved(),
                state.getReviewer(),
                state.getRefundResult(),
                state.getResponse()
        );
    }

    public record StartAgentRequest(
            @NotBlank String requestId,
            @NotBlank String userMessage
    ) {
    }

    public record ApprovalRequest(
            @NotNull Boolean approved,
            @NotBlank String reviewer,
            String note
    ) {
    }

    public record AgentRunResponse(
            String executionId,
            String status,
            String lastNodeId,
            String pendingPrompt,
            Map<String, Object> pendingContext,
            String intent,
            String orderId,
            Boolean refundEligible,
            Boolean approved,
            String reviewer,
            Object refundResult,
            String response
    ) {
    }
}
