package dev.gnustella.projectsid.ai;

import java.util.concurrent.CompletableFuture;

public interface SidPlanner {
    CompletableFuture<AgentPlan> plan(AgentSnapshot snapshot);
}
