package dev.gnustella.projectsid.game;

import dev.gnustella.projectsid.ProjectSidMod;
import dev.gnustella.projectsid.sim.Role;
import dev.gnustella.projectsid.world.SidAgentManager;
import dev.gnustella.projectsid.world.SidSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

public final class SidGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, ProjectSidMod.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPAWN_TEST =
            TEST_FUNCTIONS.register("agent_spawn_registered_and_tagged",
                    () -> SidGameTests::agentSpawnIsRegisteredAndTagged);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAX_TEST =
            TEST_FUNCTIONS.register("active_society_collects_tax",
                    () -> SidGameTests::activeSocietyCollectsTax);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOVERNANCE_TEST =
            TEST_FUNCTIONS.register("organizer_creates_autonomous_tax_proposal",
                    () -> SidGameTests::organizerCreatesAutonomousTaxProposal);

    private SidGameTests() {
    }

    public static void agentSpawnIsRegisteredAndTagged(GameTestHelper helper) {
        BlockPos spawnPosition = helper.absolutePos(new BlockPos(1, 1, 1));
        var profile = SidAgentManager.spawnAgent(helper.getLevel(), spawnPosition,
                "GameTest-Ada", "ore mining explorer", Role.MINER);
        helper.assertTrue(profile.isPresent(), "agent should be spawned");

        Entity entity = helper.getLevel().getEntity(profile.orElseThrow().id());
        helper.assertTrue(entity != null, "spawned agent entity should be present");
        helper.assertTrue(entity.getPersistentData().getBooleanOr(ProjectSidMod.AGENT_TAG, false),
                "spawned entity must carry Project Sid tag");
        helper.assertTrue(SidSavedData.get(helper.getLevel()).state().agents()
                        .containsKey(profile.orElseThrow().id()),
                "spawned profile must be in saved society state");
        helper.succeed();
    }

    public static void activeSocietyCollectsTax(GameTestHelper helper) {
        BlockPos spawnPosition = helper.absolutePos(new BlockPos(1, 1, 1));
        var profile = SidAgentManager.spawnAgent(helper.getLevel(), spawnPosition,
                "GameTest-Trader", "social market trader", Role.TRADER);
        helper.assertTrue(profile.isPresent(), "tax agent should be spawned");

        SidSavedData savedData = SidSavedData.get(helper.getLevel());
        savedData.state().setRunning(true);
        savedData.setDirty();
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(savedData.state().ticks() >= 100, "society should advance server ticks");
            helper.assertTrue(savedData.state().treasury() > 0,
                    "an active society should collect a virtual tax contribution");
            helper.succeed();
        });
    }

    public static void organizerCreatesAutonomousTaxProposal(GameTestHelper helper) {
        SidAgentManager.removeAllAgents(helper.getLevel());
        BlockPos first = helper.absolutePos(new BlockPos(1, 1, 1));
        var organizer = SidAgentManager.spawnAgent(helper.getLevel(), first,
                "GameTest-Organizer", "law vote assembly", Role.ORGANIZER);
        var guard = SidAgentManager.spawnAgent(helper.getLevel(), first.offset(3, 0, 0),
                "GameTest-Guard", "protect defend", Role.GUARD);
        var farmer = SidAgentManager.spawnAgent(helper.getLevel(), first.offset(6, 0, 0),
                "GameTest-Farmer", "crops animals", Role.FARMER);
        helper.assertTrue(organizer.isPresent(), "organizer should be spawned");
        helper.assertTrue(guard.isPresent(), "guard should be spawned");
        helper.assertTrue(farmer.isPresent(), "farmer should be spawned");

        SidSavedData savedData = SidSavedData.get(helper.getLevel());
        savedData.state().setRunning(true);
        savedData.setDirty();
        helper.runAfterDelay(650, () -> {
            helper.assertTrue(savedData.state().ticks() >= 600,
                    "governance should wait for the scheduled assembly tick");
            helper.assertTrue(savedData.state().taxRate() == 25,
                    "organizer and guard should autonomously approve a tax proposal, got "
                            + savedData.state().taxRate());
            helper.assertTrue(savedData.state().activeProposal().isEmpty(),
                    "a resolved proposal should not remain active");
            helper.succeed();
        });
    }
}
