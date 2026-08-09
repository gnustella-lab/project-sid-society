package dev.gnustella.projectsid.sim;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class SocietyEngine {
    public enum VoteResult {
        PENDING,
        PASSED,
        REJECTED,
        INVALID
    }

    private SocietyEngine() {
    }

    public static boolean registerAgent(SocietyState state, AgentProfile profile) {
        if (state == null || profile == null || state.agents().containsKey(profile.id())) {
            return false;
        }
        state.agents().put(profile.id(), profile);
        return true;
    }

    public static void setTaxRate(SocietyState state, int requestedRate) {
        int rate = Math.max(0, Math.min(100, requestedRate));
        state.setTaxRateInternal(rate);
        state.setConstitutionInternal("A aldeia compartilha recursos e aplica imposto de " + rate + "%.");
        state.clearActiveProposalInternal();
    }

    public static Optional<GovernanceProposal> proposeTaxChange(SocietyState state, UUID proposerId,
                                                                 int requestedRate, long tick) {
        if (state == null || proposerId == null || !state.agents().containsKey(proposerId)
                || state.activeProposal().isPresent()) {
            return Optional.empty();
        }
        int rate = GovernanceProposal.clampTaxRate(requestedRate);
        GovernanceProposal proposal = new GovernanceProposal(
                state.allocateProposalId(),
                proposerId,
                "Alterar imposto comunitário para " + rate + "%",
                rate,
                tick);
        state.setActiveProposalInternal(proposal);
        return Optional.of(proposal);
    }

    public static VoteResult voteOnActiveProposal(SocietyState state, UUID voterId, boolean support) {
        if (state == null || voterId == null || !state.agents().containsKey(voterId)) {
            return VoteResult.INVALID;
        }
        GovernanceProposal proposal = state.activeProposal().orElse(null);
        if (proposal == null || !proposal.castVote(voterId, support)) {
            return VoteResult.INVALID;
        }

        int electorateSize = state.agents().size();
        if (proposal.hasMajority(electorateSize)) {
            setTaxRate(state, proposal.proposedTaxRate());
            state.clearActiveProposalInternal();
            return VoteResult.PASSED;
        }
        if (proposal.hasBlockingMinority(electorateSize)
                || proposal.allEligibleAgentsVoted(electorateSize)) {
            state.clearActiveProposalInternal();
            return VoteResult.REJECTED;
        }
        return VoteResult.PENDING;
    }

    public static boolean supportsTaxProposal(AgentProfile profile, SocietyState state,
                                               GovernanceProposal proposal) {
        if (profile == null || state == null || proposal == null) {
            return false;
        }
        if (proposal.proposedTaxRate() <= state.taxRate()) {
            return profile.role() != Role.GUARD
                    && profile.role() != Role.ORGANIZER
                    && profile.role() != Role.PRIEST;
        }
        return profile.role() != Role.TRADER && profile.role() != Role.FARMER;
    }

    public static int calculateContribution(int wallet, int taxRate) {
        if (wallet <= 0) {
            return 0;
        }
        int boundedRate = Math.max(0, Math.min(100, taxRate));
        return wallet * boundedRate / 100;
    }

    public static Role chooseRole(AgentProfile profile, SocietyState state) {
        String personality = profile.personality().toLowerCase(Locale.ROOT);
        if (containsAny(personality, "min", "ore", "cave", "cavern", "ferro", "carvão", "coal")) {
            return Role.MINER;
        }
        if (containsAny(personality, "farm", "crop", "animal", "crops", "semente", "plant")) {
            return Role.FARMER;
        }
        if (containsAny(personality, "build", "construction", "architecture", "constru", "bridge")) {
            return Role.BUILDER;
        }
        if (containsAny(personality, "trade", "market", "merchant", "comer", "troca")) {
            return Role.TRADER;
        }
        if (containsAny(personality, "guard", "protect", "defend", "guarda", "prote")) {
            return Role.GUARD;
        }
        if (containsAny(personality, "priest", "faith", "relig", "sacerd", "fé")) {
            return Role.PRIEST;
        }
        if (containsAny(personality, "organ", "law", "vote", "leader", "lei", "voto")) {
            return Role.ORGANIZER;
        }
        Role[] roles = Role.values();
        int index = Math.floorMod(profile.id().hashCode(), roles.length);
        return roles[index];
    }

    public static String chooseGoal(AgentProfile profile, SocietyState state) {
        Role role = chooseRole(profile, state);
        return role.defaultGoal();
    }

    public static void recordMeme(SocietyState state, String rawTopic) {
        if (state == null || rawTopic == null) {
            return;
        }
        String topic = rawTopic.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9À-ÿ _-]", "");
        topic = topic.replaceAll("\\s+", " ");
        if (!topic.isBlank()) {
            state.incrementMeme(topic.substring(0, Math.min(32, topic.length())));
        }
    }

    public static boolean exposeToReligion(SocietyState state, UUID agentId) {
        AgentProfile profile = state == null ? null : state.agents().get(agentId);
        if (profile == null || profile.converted()) {
            return false;
        }
        profile.setConverted(true);
        state.incrementConverted();
        recordMeme(state, "spaghetti");
        return true;
    }

    public static void updateRelationship(AgentProfile source, AgentProfile target, int amount) {
        if (source != null && target != null) {
            source.adjustRelationship(target.id(), amount);
            target.adjustRelationship(source.id(), amount);
        }
    }

    private static boolean containsAny(String value, String... tokens) {
        for (String token : tokens) {
            if (value.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
