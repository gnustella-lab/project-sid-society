package dev.gnustella.projectsid.world;

import dev.gnustella.projectsid.sim.AgentProfile;
import dev.gnustella.projectsid.sim.GovernanceProposal;
import dev.gnustella.projectsid.sim.Role;
import dev.gnustella.projectsid.sim.SocietyEngine;
import dev.gnustella.projectsid.sim.SocietyState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

public final class SidSavedData extends SavedData {
    private static final String DATA_NAME = "projectsid_society";
    private static final int SCHEMA_VERSION = 2;
    private final SocietyState state;

    public SidSavedData() {
        this.state = new SocietyState();
    }

    private SidSavedData(CompoundTag tag) {
        this();
        loadTag(tag);
    }

    public static SidSavedData load(CompoundTag tag) {
        return new SidSavedData(tag);
    }

    public static SidSavedData get(ServerLevel level) {
        ServerLevel authority = level.getServer().overworld();
        return authority.getDataStorage().computeIfAbsent(SidSavedData::load, SidSavedData::new, DATA_NAME);
    }

    public SocietyState state() {
        return state;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("schemaVersion", SCHEMA_VERSION);
        tag.putBoolean("running", state.running());
        tag.putLong("ticks", state.ticks());
        tag.putInt("taxRate", state.taxRate());
        tag.putString("constitution", state.constitution());
        tag.putInt("convertedCount", state.convertedCount());
        tag.putInt("treasury", state.treasury());
        tag.putLong("nextProposalId", state.nextProposalId());

        CompoundTag memes = new CompoundTag();
        state.memes().forEach(memes::putInt);
        tag.put("memes", memes);

        ListTag agents = new ListTag();
        for (AgentProfile profile : state.profiles()) {
            agents.add(saveAgent(profile));
        }
        tag.put("agents", agents);
        state.activeProposal().ifPresent(proposal -> tag.put("activeProposal", saveProposal(proposal)));
        return tag;
    }

    private static CompoundTag saveAgent(AgentProfile profile) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", profile.id());
        tag.putString("name", profile.name());
        tag.putString("personality", profile.personality());
        tag.putString("role", profile.role().name());
        tag.putString("goal", profile.goal());
        tag.putBoolean("converted", profile.converted());
        tag.putInt("contribution", profile.contribution());
        tag.putLong("lastDecisionTick", profile.lastDecisionTick());

        CompoundTag relationships = new CompoundTag();
        profile.relationships().forEach((id, score) -> relationships.putInt(id.toString(), score));
        tag.put("relationships", relationships);
        return tag;
    }

    private static CompoundTag saveProposal(GovernanceProposal proposal) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("id", proposal.id());
        tag.putUUID("proposer", proposal.proposerId());
        tag.putString("title", proposal.title());
        tag.putInt("proposedTaxRate", proposal.proposedTaxRate());
        tag.putLong("createdTick", proposal.createdTick());
        CompoundTag votes = new CompoundTag();
        proposal.votes().forEach((id, support) -> votes.putBoolean(id.toString(), support));
        tag.put("votes", votes);
        return tag;
    }

    private void loadTag(CompoundTag tag) {
        int schemaVersion = readSchemaVersion(tag);
        boolean supportsGovernance = schemaVersion == SCHEMA_VERSION;
        state.setRunning(tag.getBoolean("running"));
        state.restoreTicks(tag.getLong("ticks"));
        if (supportsGovernance && tag.contains("nextProposalId", Tag.TAG_LONG)) {
            state.restoreNextProposalId(tag.getLong("nextProposalId"));
        }
        if (tag.contains("taxRate", Tag.TAG_INT)) {
            SocietyEngine.setTaxRate(state, tag.getInt("taxRate"));
        }
        if (tag.contains("constitution", Tag.TAG_STRING)) {
            state.setConstitutionInternal(tag.getString("constitution"));
        }
        if (tag.contains("memes", Tag.TAG_COMPOUND)) {
            CompoundTag memes = tag.getCompound("memes");
            for (String topic : memes.getAllKeys()) {
                state.restoreMeme(topic, memes.getInt(topic));
            }
        }

        int converted = 0;
        if (tag.contains("agents", Tag.TAG_LIST)) {
            ListTag agents = tag.getList("agents", Tag.TAG_COMPOUND);
            for (int index = 0; index < agents.size(); index++) {
                AgentProfile profile = loadAgent(agents.getCompound(index));
                if (profile != null && SocietyEngine.registerAgent(state, profile)) {
                    if (profile.converted()) {
                        converted++;
                    }
                }
            }
        }
        if (supportsGovernance && tag.contains("activeProposal", Tag.TAG_COMPOUND)) {
            GovernanceProposal proposal = loadProposal(tag.getCompound("activeProposal"), state);
            if (proposal != null && state.agents().containsKey(proposal.proposerId())) {
                state.restoreActiveProposal(proposal);
            }
        }
        state.restoreConvertedCount(tag.contains("convertedCount", Tag.TAG_INT)
                ? tag.getInt("convertedCount")
                : converted);
        state.restoreTreasury(tag.getInt("treasury"));
    }

    private static int readSchemaVersion(CompoundTag tag) {
        if (!tag.contains("schemaVersion", Tag.TAG_INT)) {
            return 1;
        }
        int version = tag.getInt("schemaVersion");
        return version <= 0 ? 1 : version;
    }

    private static GovernanceProposal loadProposal(CompoundTag tag, SocietyState state) {
        if (!tag.hasUUID("proposer")) {
            return null;
        }
        try {
            long id = tag.getLong("id");
            if (id < 1 || !state.agents().containsKey(tag.getUUID("proposer"))) {
                return null;
            }
            GovernanceProposal proposal = new GovernanceProposal(
                    id,
                    tag.getUUID("proposer"),
                    tag.getString("title"),
                    tag.getInt("proposedTaxRate"),
                    tag.getLong("createdTick"));
            if (tag.contains("votes", Tag.TAG_COMPOUND)) {
                CompoundTag votes = tag.getCompound("votes");
                for (String key : votes.getAllKeys()) {
                    if (!votes.contains(key, Tag.TAG_BYTE)) {
                        continue;
                    }
                    try {
                        UUID voterId = UUID.fromString(key);
                        if (state.agents().containsKey(voterId)) {
                            proposal.restoreVote(voterId, votes.getBoolean(key));
                        }
                    } catch (IllegalArgumentException ignored) {
                        // A malformed voter UUID must not prevent the world from loading.
                    }
                }
            }
            return proposal;
        } catch (RuntimeException invalidProposal) {
            return null;
        }
    }

    private static AgentProfile loadAgent(CompoundTag tag) {
        if (!tag.hasUUID("id")) {
            return null;
        }
        try {
            AgentProfile profile = AgentProfile.create(
                    tag.getUUID("id"),
                    tag.getString("name"),
                    tag.getString("personality"));
            profile.setRole(Role.fromName(tag.getString("role")));
            profile.setGoal(tag.getString("goal"));
            profile.setConverted(tag.getBoolean("converted"));
            profile.restoreContribution(tag.getInt("contribution"));
            profile.setLastDecisionTick(tag.getLong("lastDecisionTick"));
            if (tag.contains("relationships", Tag.TAG_COMPOUND)) {
                CompoundTag relationships = tag.getCompound("relationships");
                for (String key : relationships.getAllKeys()) {
                    try {
                        profile.adjustRelationship(UUID.fromString(key), relationships.getInt(key));
                    } catch (IllegalArgumentException ignored) {
                        // A malformed relationship must not prevent the rest of the world from loading.
                    }
                }
            }
            return profile;
        } catch (RuntimeException invalidAgent) {
            return null;
        }
    }
}
