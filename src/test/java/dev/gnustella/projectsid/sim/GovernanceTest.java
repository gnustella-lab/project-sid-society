package dev.gnustella.projectsid.sim;

import dev.gnustella.projectsid.world.SidSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GovernanceTest {
    private static final UUID ADA = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID CARL = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID UNKNOWN = UUID.fromString("00000000-0000-0000-0000-000000000099");

    @Test
    void proposalRequiresRegisteredProposerAndOnlyOneCanBeActive() {
        SocietyState state = societyWithThreeAgents();

        assertTrue(SocietyEngine.proposeTaxChange(state, ADA, 25, 600).isPresent());
        assertTrue(state.activeProposal().isPresent());
        assertEquals(25, state.activeProposal().orElseThrow().proposedTaxRate());
        assertTrue(SocietyEngine.proposeTaxChange(state, BOB, 30, 600).isEmpty());
        assertTrue(SocietyEngine.proposeTaxChange(state, UNKNOWN, 30, 600).isEmpty());
    }

    @Test
    void majorityPassesProposalAndAppliesTaxRate() {
        SocietyState state = societyWithThreeAgents();
        assertTrue(SocietyEngine.proposeTaxChange(state, ADA, 30, 600).isPresent());

        assertEquals(SocietyEngine.VoteResult.PENDING,
                SocietyEngine.voteOnActiveProposal(state, ADA, true));
        assertEquals(SocietyEngine.VoteResult.PASSED,
                SocietyEngine.voteOnActiveProposal(state, BOB, true));

        assertEquals(30, state.taxRate());
        assertTrue(state.constitution().contains("30%"));
        assertTrue(state.activeProposal().isEmpty());
    }

    @Test
    void majorityRejectsProposalAndDuplicateVotesAreIgnored() {
        SocietyState state = societyWithThreeAgents();
        assertTrue(SocietyEngine.proposeTaxChange(state, ADA, 5, 600).isPresent());

        assertEquals(SocietyEngine.VoteResult.PENDING,
                SocietyEngine.voteOnActiveProposal(state, ADA, false));
        assertEquals(SocietyEngine.VoteResult.INVALID,
                SocietyEngine.voteOnActiveProposal(state, ADA, true));
        assertEquals(SocietyEngine.VoteResult.REJECTED,
                SocietyEngine.voteOnActiveProposal(state, BOB, false));

        assertEquals(20, state.taxRate());
        assertTrue(state.activeProposal().isEmpty());
    }

    @Test
    void activeProposalRoundTripsThroughSavedData() {
        SidSavedData savedData = new SidSavedData();
        SocietyState state = savedData.state();
        registerThreeAgents(state);
        assertTrue(SocietyEngine.proposeTaxChange(state, ADA, 35, 1_200).isPresent());
        assertEquals(SocietyEngine.VoteResult.PENDING,
                SocietyEngine.voteOnActiveProposal(state, ADA, true));

        CompoundTag serialized = savedData.save(new CompoundTag());
        SocietyState restored = SidSavedData.load(serialized).state();

        assertEquals(3, restored.agents().size());
        assertTrue(restored.activeProposal().isPresent());
        assertEquals(35, restored.activeProposal().orElseThrow().proposedTaxRate());
        assertEquals(1, restored.activeProposal().orElseThrow().votesFor());
        assertEquals(1_200, restored.activeProposal().orElseThrow().createdTick());
    }

    @Test
    void resetStartsACompletelyNewSociety() {
        SocietyState state = societyWithThreeAgents();
        state.setRunning(true);
        state.restoreTreasury(900);
        state.restoreTicks(600);
        SocietyEngine.recordMeme(state, "assembly");
        assertTrue(SocietyEngine.proposeTaxChange(state, ADA, 30, 600).isPresent());

        state.reset();

        assertTrue(state.agents().isEmpty());
        assertFalse(state.running());
        assertEquals(0, state.ticks());
        assertEquals(0, state.treasury());
        assertTrue(state.memes().isEmpty());
        assertEquals(20, state.taxRate());
        assertTrue(state.activeProposal().isEmpty());
    }

    @Test
    void unknownPersistedVotersDoNotCountAfterReload() {
        SidSavedData savedData = new SidSavedData();
        SocietyState state = savedData.state();
        registerThreeAgents(state);
        assertTrue(SocietyEngine.proposeTaxChange(state, ADA, 35, 1_200).isPresent());
        assertEquals(SocietyEngine.VoteResult.PENDING,
                SocietyEngine.voteOnActiveProposal(state, ADA, true));

        CompoundTag serialized = savedData.save(new CompoundTag());
        CompoundTag proposal = serialized.getCompoundOrEmpty("activeProposal");
        CompoundTag votes = proposal.getCompoundOrEmpty("votes");
        votes.putBoolean(UNKNOWN.toString(), true);
        proposal.put("votes", votes);
        serialized.put("activeProposal", proposal);

        SocietyState restored = SidSavedData.load(serialized).state();

        assertTrue(restored.activeProposal().isPresent());
        assertEquals(1, restored.activeProposal().orElseThrow().votesFor());
        assertEquals(1, restored.activeProposal().orElseThrow().votesCast());
    }

    @Test
    void legacyAndFutureSchemasDoNotInventActiveGovernance() {
        CompoundTag legacy = new CompoundTag();
        ListTag agents = new ListTag();
        CompoundTag ada = new CompoundTag();
        ada.putString("id", ADA.toString());
        ada.putString("name", "Ada");
        ada.putString("personality", "organizer");
        agents.add(ada);
        legacy.put("agents", agents);

        SocietyState restoredLegacy = SidSavedData.load(legacy).state();
        assertTrue(restoredLegacy.activeProposal().isEmpty());
        assertEquals(2, SidSavedData.load(legacy).save(new CompoundTag()).getIntOr("schemaVersion", 0));

        CompoundTag future = new CompoundTag();
        future.putInt("schemaVersion", 99);
        future.putLong("nextProposalId", 999);
        assertTrue(SidSavedData.load(future).state().activeProposal().isEmpty());
        assertEquals(1, SidSavedData.load(future).state().nextProposalId());
    }

    @Test
    void administrativeTaxOverrideCancelsActiveProposal() {
        SocietyState state = societyWithThreeAgents();
        assertTrue(SocietyEngine.proposeTaxChange(state, ADA, 35, 1_200).isPresent());

        SocietyEngine.setTaxRate(state, 10);

        assertEquals(10, state.taxRate());
        assertTrue(state.activeProposal().isEmpty());
    }

    private static SocietyState societyWithThreeAgents() {
        SocietyState state = new SocietyState();
        registerThreeAgents(state);
        return state;
    }

    private static void registerThreeAgents(SocietyState state) {
        assertTrue(SocietyEngine.registerAgent(state,
                AgentProfile.create(ADA, "Ada", "organizer and civic")));
        assertTrue(SocietyEngine.registerAgent(state,
                AgentProfile.create(BOB, "Bob", "farmer and social")));
        assertTrue(SocietyEngine.registerAgent(state,
                AgentProfile.create(CARL, "Carl", "guard and protector")));
    }
}
