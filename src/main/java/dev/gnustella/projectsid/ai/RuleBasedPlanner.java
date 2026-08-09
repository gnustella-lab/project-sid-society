package dev.gnustella.projectsid.ai;

import dev.gnustella.projectsid.sim.Role;

import java.util.concurrent.CompletableFuture;

public final class RuleBasedPlanner implements SidPlanner {
    @Override
    public CompletableFuture<AgentPlan> plan(AgentSnapshot snapshot) {
        Role role = Role.fromName(snapshot.role());
        String speech = switch (role) {
            case FARMER -> "I will care for the village crops.";
            case MINER -> "I will search for ore and bring back resources.";
            case BUILDER -> "I will improve the shared infrastructure.";
            case TRADER -> "I will connect villagers and facilitate trades.";
            case GUARD -> "I will watch the surroundings and protect the community.";
            case EXPLORER -> "I will map the territory and return with discoveries.";
            case PRIEST -> "I will share a story about the Spaghetti faith.";
            case ORGANIZER -> "I will call an assembly to discuss the law.";
        };
        String meme = switch (role) {
            case FARMER -> "harvest";
            case MINER -> "ore";
            case BUILDER -> "building";
            case TRADER -> "trade";
            case GUARD -> "watch";
            case EXPLORER -> "map";
            case PRIEST -> "faith";
            case ORGANIZER -> "assembly";
        };
        return CompletableFuture.completedFuture(new AgentPlan(role, role.defaultGoal(), speech,
                meme, role == Role.PRIEST));
    }
}
