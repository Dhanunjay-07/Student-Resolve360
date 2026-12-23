package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardResponseDTO {

    private long totalRequests;
    private long totalTasks;
    private long submittedRequests;
    private long analyzingRequests;
    private long assignedRequests;
    private long inProgressRequests;
    private long waitingRequests;
    private long resolvedRequests;
    private long closedRequests;
    private long escalatedRequests;
    private long openRequests;
    private long pendingRequests;
    private long pendingTasks;
    private long inProgressTasks;
    private long completedTasks;
    private long blockedTasks;
}
