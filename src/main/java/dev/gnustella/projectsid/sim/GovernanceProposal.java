package dev.gnustella.projectsid.sim;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class GovernanceProposal {
    private static final int MAX_TITLE_LENGTH = 96;

    private final long id;
    private final UUID proposerId;
    private final String title;
    private final int proposedTaxRate;
    private final long createdTick;
    private final Map<UUID, Boolean> votes = new LinkedHashMap<>();

    public GovernanceProposal(long id, UUID proposerId, String title, int proposedTaxRate, long createdTick) {
        if (proposerId == null) {
            throw new IllegalArgumentException("Proposal proposer cannot be null");
        }
        this.id = Math.max(1, id);
        this.proposerId = proposerId;
        this.title = sanitizeTitle(title);
        this.proposedTaxRate = clampTaxRate(proposedTaxRate);
        this.createdTick = Math.max(0, createdTick);
    }

    public long id() {
        return id;
    }

    public UUID proposerId() {
        return proposerId;
    }

    public String title() {
        return title;
    }

    public int proposedTaxRate() {
        return proposedTaxRate;
    }

    public long createdTick() {
        return createdTick;
    }

    public Map<UUID, Boolean> votes() {
        return Collections.unmodifiableMap(votes);
    }

    public boolean hasVoted(UUID voterId) {
        return voterId != null && votes.containsKey(voterId);
    }

    public boolean castVote(UUID voterId, boolean support) {
        if (voterId == null || votes.containsKey(voterId)) {
            return false;
        }
        votes.put(voterId, support);
        return true;
    }

    public void restoreVote(UUID voterId, boolean support) {
        if (voterId != null && !votes.containsKey(voterId)) {
            votes.put(voterId, support);
        }
    }

    public int votesFor() {
        return (int) votes.values().stream().filter(Boolean::booleanValue).count();
    }

    public int votesAgainst() {
        return votes.size() - votesFor();
    }

    public int votesCast() {
        return votes.size();
    }

    public boolean hasMajority(int electorateSize) {
        return electorateSize > 0 && votesFor() * 2 > electorateSize;
    }

    public boolean hasBlockingMinority(int electorateSize) {
        return electorateSize > 0 && votesAgainst() * 2 >= electorateSize;
    }

    public boolean allEligibleAgentsVoted(int electorateSize) {
        return electorateSize > 0 && votesCast() >= electorateSize;
    }

    public static int clampTaxRate(int rate) {
        return Math.max(0, Math.min(100, rate));
    }

    private static String sanitizeTitle(String rawTitle) {
        if (rawTitle == null || rawTitle.isBlank()) {
            return "Alteração da taxa de contribuição comunitária";
        }
        String normalized = rawTitle.trim().replaceAll("\\s+", " ");
        return normalized.substring(0, Math.min(MAX_TITLE_LENGTH, normalized.length()));
    }
}
