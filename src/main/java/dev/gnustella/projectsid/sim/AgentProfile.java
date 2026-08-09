package dev.gnustella.projectsid.sim;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class AgentProfile {
    private final UUID id;
    private final String name;
    private final String personality;
    private Role role;
    private String goal;
    private boolean converted;
    private int contribution;
    private long lastDecisionTick;
    private final Map<UUID, Integer> relationships = new LinkedHashMap<>();

    private AgentProfile(UUID id, String name, String personality) {
        this.id = id;
        this.name = name;
        this.personality = personality == null || personality.isBlank() ? "curious and social" : personality;
        this.role = Role.EXPLORER;
        this.goal = this.role.defaultGoal();
    }

    public static AgentProfile create(UUID id, String name, String personality) {
        if (id == null) {
            throw new IllegalArgumentException("Agent UUID cannot be null");
        }
        String safeName = name == null || name.isBlank() ? "Unnamed" : name.trim();
        return new AgentProfile(id, safeName, personality);
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String personality() {
        return personality;
    }

    public Role role() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role == null ? Role.EXPLORER : role;
        this.goal = this.role.defaultGoal();
    }

    public String goal() {
        return goal;
    }

    public void setGoal(String goal) {
        if (goal != null && !goal.isBlank()) {
            this.goal = goal.trim();
        }
    }

    public boolean converted() {
        return converted;
    }

    public void setConverted(boolean converted) {
        this.converted = converted;
    }

    public int contribution() {
        return contribution;
    }

    public void addContribution(int amount) {
        if (amount > 0) {
            contribution = (int) Math.min(Integer.MAX_VALUE, (long) contribution + amount);
        }
    }

    public void restoreContribution(int contribution) {
        this.contribution = Math.max(0, contribution);
    }

    public long lastDecisionTick() {
        return lastDecisionTick;
    }

    public void setLastDecisionTick(long lastDecisionTick) {
        this.lastDecisionTick = Math.max(0, lastDecisionTick);
    }

    public Map<UUID, Integer> relationships() {
        return Collections.unmodifiableMap(relationships);
    }

    public int relationshipWith(UUID other) {
        return relationships.getOrDefault(other, 0);
    }

    public void adjustRelationship(UUID other, int amount) {
        if (other == null || other.equals(id)) {
            return;
        }
        relationships.put(other, Math.max(-100, Math.min(100, relationshipWith(other) + amount)));
    }
}
