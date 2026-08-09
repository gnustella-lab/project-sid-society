package dev.gnustella.projectsid.ai;

import dev.gnustella.projectsid.sim.Role;

public record AgentPlan(Role role, String goal, String speech, String meme, boolean preach) {
    public AgentPlan {
        role = role == null ? Role.EXPLORER : role;
        goal = clean(goal, role.defaultGoal(), 120);
        speech = clean(speech, "I am observing the village.", 180);
        meme = clean(meme, "community", 32);
    }

    private static String clean(String value, String fallback, int maxLength) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String normalized = value.replaceAll("[\\r\\n]", " ").trim();
        return normalized.substring(0, Math.min(maxLength, normalized.length()));
    }
}
