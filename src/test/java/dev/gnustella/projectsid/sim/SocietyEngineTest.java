package dev.gnustella.projectsid.sim;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SocietyEngineTest {
    private static final UUID ADA = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void registrationRejectsDuplicateUuid() {
        SocietyState state = new SocietyState();
        AgentProfile agent = AgentProfile.create(ADA, "Ada", "curious explorer");

        assertTrue(SocietyEngine.registerAgent(state, agent));
        assertFalse(SocietyEngine.registerAgent(state, agent));
        assertEquals(1, state.agents().size());
    }

    @Test
    void taxRateIsClampedAndConstitutionChanges() {
        SocietyState state = new SocietyState();

        assertEquals(20, state.taxRate());
        SocietyEngine.setTaxRate(state, 5);
        assertEquals(5, state.taxRate());
        assertTrue(state.constitution().contains("5%"));

        SocietyEngine.setTaxRate(state, 120);
        assertEquals(100, state.taxRate());
        SocietyEngine.setTaxRate(state, -10);
        assertEquals(0, state.taxRate());
    }

    @Test
    void traitKeywordsProduceStableRoles() {
        SocietyState state = new SocietyState();
        AgentProfile miner = AgentProfile.create(ADA, "Ada", "loves ore, caves and mining");
        AgentProfile farmer = AgentProfile.create(BOB, "Bob", "cares about crops and animals");

        assertEquals(Role.MINER, SocietyEngine.chooseRole(miner, state));
        assertEquals(Role.FARMER, SocietyEngine.chooseRole(farmer, state));
    }

    @Test
    void memesCountAndReligionRequiresExposure() {
        SocietyState state = new SocietyState();

        SocietyEngine.recordMeme(state, "dance");
        SocietyEngine.recordMeme(state, "dance");
        SocietyEngine.recordMeme(state, "eco");
        assertEquals(2, state.memeCount("dance"));
        assertEquals(1, state.memeCount("eco"));

        AgentProfile agent = AgentProfile.create(ADA, "Ada", "social");
        assertTrue(SocietyEngine.registerAgent(state, agent));
        assertFalse(agent.converted());
        SocietyEngine.exposeToReligion(state, ADA);
        assertTrue(agent.converted());
        assertEquals(1, state.convertedCount());
    }

    @Test
    void persistentCountersSaturateInsteadOfOverflowing() {
        SocietyState state = new SocietyState();
        AgentProfile agent = AgentProfile.create(ADA, "Ada", "social");
        agent.restoreContribution(Integer.MAX_VALUE);
        agent.addContribution(1);
        state.restoreTreasury(Integer.MAX_VALUE);
        state.addTreasury(1);
        state.restoreMeme("dance", Integer.MAX_VALUE);
        SocietyEngine.recordMeme(state, "dance");

        assertEquals(Integer.MAX_VALUE, agent.contribution());
        assertEquals(Integer.MAX_VALUE, state.treasury());
        assertEquals(Integer.MAX_VALUE, state.memeCount("dance"));
    }
}
