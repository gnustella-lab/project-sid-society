package dev.gnustella.projectsid.sim;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class SocietyState {
    private final Map<UUID, AgentProfile> agents = new LinkedHashMap<>();
    private final Map<String, Integer> memes = new LinkedHashMap<>();
    private int taxRate = 20;
    private String constitution = defaultConstitution();
    private boolean running;
    private long ticks;
    private int convertedCount;
    private int treasury;
    private long nextProposalId = 1;
    private GovernanceProposal activeProposal;

    public Map<UUID, AgentProfile> agents() {
        return agents;
    }

    public Collection<AgentProfile> profiles() {
        return Collections.unmodifiableCollection(agents.values());
    }

    public Map<String, Integer> memes() {
        return Collections.unmodifiableMap(memes);
    }

    public int taxRate() {
        return taxRate;
    }

    void setTaxRateInternal(int taxRate) {
        this.taxRate = Math.max(0, Math.min(100, taxRate));
    }

    public String constitution() {
        return constitution;
    }

    public void setConstitutionInternal(String constitution) {
        this.constitution = constitution == null || constitution.isBlank()
                ? defaultConstitution()
                : constitution;
    }

    public boolean running() {
        return running;
    }

    public void setRunning(boolean running) {
        this.running = running;
    }

    public long ticks() {
        return ticks;
    }

    public void advanceTick() {
        ticks++;
    }

    public void restoreTicks(long ticks) {
        this.ticks = Math.max(0, ticks);
    }

    public int memeCount(String topic) {
        return memes.getOrDefault(topic, 0);
    }

    void incrementMeme(String topic) {
        memes.merge(topic, 1, (current, ignored) ->
                current == Integer.MAX_VALUE ? Integer.MAX_VALUE : current + 1);
    }

    public void restoreMeme(String topic, int count) {
        if (topic != null && !topic.isBlank() && count > 0) {
            memes.put(topic, count);
        }
    }

    public int convertedCount() {
        return convertedCount;
    }

    void incrementConverted() {
        if (convertedCount < Integer.MAX_VALUE) {
            convertedCount++;
        }
    }

    public void restoreConvertedCount(int count) {
        convertedCount = Math.max(0, count);
    }

    public int treasury() {
        return treasury;
    }

    public void addTreasury(int amount) {
        if (amount > 0) {
            treasury = (int) Math.min(Integer.MAX_VALUE, (long) treasury + amount);
        }
    }

    public void restoreTreasury(int amount) {
        treasury = Math.max(0, amount);
    }

    public Optional<GovernanceProposal> activeProposal() {
        return Optional.ofNullable(activeProposal);
    }

    public long nextProposalId() {
        return nextProposalId;
    }

    long allocateProposalId() {
        return nextProposalId++;
    }

    void setActiveProposalInternal(GovernanceProposal proposal) {
        activeProposal = proposal;
    }

    void clearActiveProposalInternal() {
        activeProposal = null;
    }

    public void restoreActiveProposal(GovernanceProposal proposal) {
        activeProposal = proposal;
        if (proposal != null) {
            nextProposalId = Math.max(nextProposalId, proposal.id() + 1);
        }
    }

    public void restoreNextProposalId(long nextProposalId) {
        this.nextProposalId = Math.max(this.nextProposalId, Math.max(1, nextProposalId));
    }

    public void reset() {
        agents.clear();
        memes.clear();
        taxRate = 20;
        constitution = defaultConstitution();
        running = false;
        ticks = 0;
        convertedCount = 0;
        treasury = 0;
        nextProposalId = 1;
        activeProposal = null;
    }

    public static String defaultConstitution() {
        return "A aldeia compartilha recursos e começa com imposto de 20%.";
    }
}
