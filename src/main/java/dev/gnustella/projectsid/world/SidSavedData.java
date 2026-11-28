package dev.gnustella.projectsid.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.gnustella.projectsid.ProjectSidMod;
import dev.gnustella.projectsid.sim.AgentProfile;
import dev.gnustella.projectsid.sim.GovernanceProposal;
import dev.gnustella.projectsid.sim.Role;
import dev.gnustella.projectsid.sim.SocietyEngine;
import dev.gnustella.projectsid.sim.SocietyState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.UUID;

public final class SidSavedData extends SavedData {
    private static final String DATA_NAME = "society";
    private static final int SCHEMA_VERSION = 2;

    // Keep the existing NBT schema by bridging it through a Codec, as required by Minecraft 26.3.
    private static final Codec<SidSavedData> CODEC = CompoundTag.CODEC.comapFlatMap(
            tag -> DataResult.success(load(tag)),
            SidSavedData::save);

    public static final SavedDataType<SidSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ProjectSidMod.MODID, DATA_NAME),
            SidSavedData::new,
            CODEC);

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
        return level.getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    public SocietyState state() {
        return state;
    }

    public CompoundTag save() {
        return save(new CompoundTag());
    }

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
        tag.putString("id", profile.id().toString());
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
        tag.putString("proposer", proposal.proposerId().toString());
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
        state.setRunning(tag.getBooleanOr("running", false));
        state.restoreTicks(tag.getLongOr("ticks", 0L));
        if (supportsGovernance && tag.contains("nextProposalId")) {
            state.restoreNextProposalId(tag.getLongOr("nextProposalId", 0L));
        }
        if (tag.contains("taxRate")) {
            SocietyEngine.setTaxRate(state, tag.getIntOr("taxRate", 0));
        }
        if (tag.contains("constitution")) {
            state.setConstitutionInternal(tag.getStringOr("constitution", ""));
        }
        if (tag.contains("memes")) {
            CompoundTag memes = tag.getCompoundOrEmpty("memes");
            for (String topic : memes.keySet()) {
                state.restoreMeme(topic, memes.getIntOr(topic, 0));
            }
        }

        int converted = 0;
        if (tag.contains("agents")) {
            ListTag agents = tag.getListOrEmpty("agents");
            for (int index = 0; index < agents.size(); index++) {
                AgentProfile profile = loadAgent(agents.getCompoundOrEmpty(index));
                if (profile != null && SocietyEngine.registerAgent(state, profile)) {
                    if (profile.converted()) {
                        converted++;
                    }
                }
            }
        }
        if (supportsGovernance && tag.contains("activeProposal")) {
            GovernanceProposal proposal = loadProposal(tag.getCompoundOrEmpty("activeProposal"), state);
            if (proposal != null && state.agents().containsKey(proposal.proposerId())) {
                state.restoreActiveProposal(proposal);
            }
        }
        state.restoreConvertedCount(tag.contains("convertedCount")
                ? tag.getIntOr("convertedCount", 0)
                : converted);
        state.restoreTreasury(tag.getIntOr("treasury", 0));
    }

    private static int readSchemaVersion(CompoundTag tag) {
        if (!tag.contains("schemaVersion")) {
            return 1;
        }
        int version = tag.getIntOr("schemaVersion", 1);
        return version <= 0 ? 1 : version;
    }

    private static GovernanceProposal loadProposal(CompoundTag tag, SocietyState state) {
        UUID proposer = readUuid(tag, "proposer");
        if (proposer == null) {
            return null;
        }
        try {
            long id = tag.getLongOr("id", 0L);
            if (id < 1 || !state.agents().containsKey(proposer)) {
                return null;
            }
            GovernanceProposal proposal = new GovernanceProposal(
                    id,
                    proposer,
                    tag.getStringOr("title", ""),
                    tag.getIntOr("proposedTaxRate", 0),
                    tag.getLongOr("createdTick", 0L));
            if (tag.contains("votes")) {
                CompoundTag votes = tag.getCompoundOrEmpty("votes");
                for (String key : votes.keySet()) {
                    if (!votes.contains(key)) {
                        continue;
                    }
                    try {
                        UUID voterId = UUID.fromString(key);
                        if (state.agents().containsKey(voterId)) {
                            proposal.restoreVote(voterId, votes.getBooleanOr(key, false));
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
        UUID id = readUuid(tag, "id");
        if (id == null) {
            return null;
        }
        try {
            AgentProfile profile = AgentProfile.create(
                    id,
                    tag.getStringOr("name", ""),
                    tag.getStringOr("personality", ""));
            profile.setRole(Role.fromName(tag.getStringOr("role", "")));
            profile.setGoal(tag.getStringOr("goal", ""));
            profile.setConverted(tag.getBooleanOr("converted", false));
            profile.restoreContribution(tag.getIntOr("contribution", 0));
            profile.setLastDecisionTick(tag.getLongOr("lastDecisionTick", 0L));
            if (tag.contains("relationships")) {
                CompoundTag relationships = tag.getCompoundOrEmpty("relationships");
                for (String key : relationships.keySet()) {
                    try {
                        profile.adjustRelationship(UUID.fromString(key), relationships.getIntOr(key, 0));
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

    private static UUID readUuid(CompoundTag tag, String key) {
        if (!tag.contains(key)) {
            return null;
        }
        try {
            return UUID.fromString(tag.getStringOr(key, ""));
        } catch (IllegalArgumentException invalidUuid) {
            return null;
        }
    }
}
