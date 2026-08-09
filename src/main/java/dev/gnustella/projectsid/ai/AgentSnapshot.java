package dev.gnustella.projectsid.ai;

import dev.gnustella.projectsid.sim.AgentProfile;
import dev.gnustella.projectsid.sim.SocietyState;

import java.util.Map;
import java.util.UUID;

public record AgentSnapshot(UUID id, String name, String personality, String goal,
                            String role, int taxRate, Map<String, Integer> memes) {
    public static AgentSnapshot from(AgentProfile profile, SocietyState state) {
        return new AgentSnapshot(profile.id(), profile.name(), profile.personality(), profile.goal(),
                profile.role().name(), state.taxRate(), Map.copyOf(state.memes()));
    }
}
