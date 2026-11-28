package dev.gnustella.projectsid.world;

import dev.gnustella.projectsid.ProjectSidMod;
import dev.gnustella.projectsid.ai.AgentPlan;
import dev.gnustella.projectsid.ai.AgentSnapshot;
import dev.gnustella.projectsid.ai.OpenAiCompatiblePlanner;
import dev.gnustella.projectsid.ai.SidPlanner;
import dev.gnustella.projectsid.config.SidConfig;
import dev.gnustella.projectsid.sim.AgentProfile;
import dev.gnustella.projectsid.sim.GovernanceProposal;
import dev.gnustella.projectsid.sim.Role;
import dev.gnustella.projectsid.sim.SocietyEngine;
import dev.gnustella.projectsid.sim.SocietyState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class SidAgentManager {
    private static final int DECISION_INTERVAL = 100;
    private static final long GOVERNANCE_INTERVAL = 600;
    private static final double SOCIAL_RADIUS = 12.0D;
    private static final int MAX_PENDING_LLM_REQUESTS = 32;
    private static final SidPlanner REMOTE_PLANNER = new OpenAiCompatiblePlanner();
    private static final Map<UUID, CompletableFuture<AgentPlan>> PENDING_PLANS = new ConcurrentHashMap<>();
    private static final Map<UUID, AgentPlan> READY_PLANS = new ConcurrentHashMap<>();
    private static final Map<UUID, String> LAST_SPEECH = new ConcurrentHashMap<>();
    private static final AtomicLong PLAN_EPOCH = new AtomicLong();

    private SidAgentManager() {
    }

    @SubscribeEvent
    public static void onServerTickEnd(ServerTickEvent.Post event) {
        tick(event.getServer());
    }

    public static void tick(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        SidSavedData savedData = SidSavedData.get(overworld);
        SocietyState state = savedData.state();
        if (!state.running()) {
            return;
        }

        state.advanceTick();
        if (state.ticks() % DECISION_INTERVAL != 0) {
            return;
        }

        List<AgentProfile> profiles = new ArrayList<>(state.profiles());
        for (AgentProfile profile : profiles) {
            Entity entity = findEntity(server, profile.id());
            if (entity instanceof Villager villager && villager.isAlive()) {
                think(server, savedData, villager, profile);
            }
        }
        if (state.ticks() % GOVERNANCE_INTERVAL == 0) {
            runGovernance(server, savedData, profiles);
        }
        savedData.setDirty();

        if (state.ticks() % 600 == 0 && !profiles.isEmpty()) {
            broadcast(server, "The assembly of " + profiles.size() + " agents recorded "
                    + state.memeCount("assembly") + " meetings, treasury " + state.treasury()
                    + ", and tax " + state.taxRate() + "%.");
        }
    }

    public static Optional<AgentProfile> spawnAgent(ServerLevel level, BlockPos position, String name,
                                                     String personality, Role requestedRole) {
        if (level.dimension() != Level.OVERWORLD) {
            return Optional.empty();
        }
        SidSavedData savedData = SidSavedData.get(level);
        SocietyState state = savedData.state();
        Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (villager == null) {
            return Optional.empty();
        }

        BlockPos safePosition = position.above();
        villager.snapTo(safePosition.getX() + 0.5D, safePosition.getY(), safePosition.getZ() + 0.5D,
                0.0F, 0.0F);
        villager.setPersistenceRequired();
        villager.setCustomNameVisible(true);
        villager.getPersistentData().putBoolean(ProjectSidMod.AGENT_TAG, true);
        if (!level.addFreshEntity(villager)) {
            return Optional.empty();
        }

        AgentProfile profile = AgentProfile.create(villager.getUUID(), name, personality);
        Role role = requestedRole == null ? SocietyEngine.chooseRole(profile, state) : requestedRole;
        profile.setRole(role);
        if (!SocietyEngine.registerAgent(state, profile)) {
            villager.remove(Entity.RemovalReason.DISCARDED);
            return Optional.empty();
        }
        updateName(villager, profile);
        savedData.setDirty();
        return Optional.of(profile);
    }

    public static int removeAllAgents(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) {
            return 0;
        }
        SidSavedData savedData = SidSavedData.get(level);
        int removed = 0;
        for (AgentProfile profile : new ArrayList<>(savedData.state().profiles())) {
            Entity entity = level.getEntity(profile.id());
            if (entity != null) {
                entity.remove(Entity.RemovalReason.DISCARDED);
                removed++;
            }
        }
        savedData.state().reset();
        PLAN_EPOCH.incrementAndGet();
        PENDING_PLANS.values().forEach(future -> future.cancel(true));
        PENDING_PLANS.clear();
        READY_PLANS.clear();
        LAST_SPEECH.clear();
        savedData.setDirty();
        return removed;
    }

    public static String describe(SocietyState state) {
        String proposal = state.activeProposal()
                .map(active -> "#" + active.id() + " (" + active.votesFor() + "/"
                        + active.votesCast() + ")")
                .orElse("none");
        return "agents=" + state.agents().size()
                + ", active=" + state.running()
                + ", tax=" + state.taxRate() + "%"
                + ", treasury=" + state.treasury()
                + ", converted=" + state.convertedCount()
                + ", memes=" + state.memes().size()
                + ", proposal=" + proposal;
    }

    private static void think(MinecraftServer server, SidSavedData savedData, Villager villager,
                              AgentProfile profile) {
        SocietyState state = savedData.state();
        profile.setLastDecisionTick(state.ticks());

        AgentPlan readyPlan = READY_PLANS.remove(profile.id());
        if (readyPlan != null) {
            profile.setRole(readyPlan.role());
            profile.setGoal(readyPlan.goal());
            LAST_SPEECH.put(profile.id(), readyPlan.speech());
            SocietyEngine.recordMeme(state, readyPlan.meme());
        } else {
            profile.setGoal(profile.role().defaultGoal());
        }
        if (SidConfig.LLM_ENABLED.get()) {
            requestPlan(profile, state);
        }
        updateName(villager, profile);

        int contribution = SocietyEngine.calculateContribution(100, state.taxRate());
        profile.addContribution(contribution);
        state.addTreasury(contribution);

        switch (profile.role()) {
            case FARMER -> actFarmer(savedData, villager, profile);
            case MINER -> actMiner(savedData, villager, profile);
            case BUILDER -> actBuilder(savedData, villager, profile);
            case TRADER -> actTrader(savedData, villager, profile);
            case GUARD -> actGuard(savedData, villager, profile);
            case EXPLORER -> actExplorer(savedData, villager, profile);
            case PRIEST -> actPriest(server, savedData, villager, profile);
            case ORGANIZER -> actOrganizer(savedData, villager, profile);
        }

        socialize(savedData, villager, profile);
        if (state.ticks() % 500 == 0) {
            broadcast(server, speech(profile));
        }
    }

    private static void requestPlan(AgentProfile profile, SocietyState state) {
        if (PENDING_PLANS.containsKey(profile.id()) || PENDING_PLANS.size() >= MAX_PENDING_LLM_REQUESTS) {
            return;
        }
        AgentSnapshot snapshot = AgentSnapshot.from(profile, state);
        long epoch = PLAN_EPOCH.get();
        CompletableFuture<AgentPlan> future = REMOTE_PLANNER.plan(snapshot);
        PENDING_PLANS.put(profile.id(), future);
        future.whenComplete((plan, error) -> {
            PENDING_PLANS.remove(profile.id());
            if (epoch == PLAN_EPOCH.get() && error == null && plan != null) {
                READY_PLANS.put(profile.id(), plan);
            }
        });
    }

    private static void actFarmer(SidSavedData savedData, Villager villager, AgentProfile profile) {
        if (harvestNearby(villager, 8)) {
            SocietyEngine.recordMeme(savedData.state(), "harvest");
            villager.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        } else {
            walkToRandom(villager, 8, 0.7D, savedData.state().ticks());
        }
    }

    private static void actMiner(SidSavedData savedData, Villager villager, AgentProfile profile) {
        if (mineNearby(villager, 6)) {
            SocietyEngine.recordMeme(savedData.state(), "ore");
            villager.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        } else {
            walkToRandom(villager, 7, 0.65D, savedData.state().ticks() + 13);
        }
    }

    private static void actBuilder(SidSavedData savedData, Villager villager, AgentProfile profile) {
        BlockPos base = villager.blockPosition();
        BlockPos torchPos = base.above();
        if (villager.level().isEmptyBlock(torchPos)
                && villager.level().getBlockState(base).isFaceSturdy(villager.level(), base, Direction.UP)) {
            if (villager.level().setBlock(torchPos, Blocks.TORCH.defaultBlockState(), 3)) {
                SocietyEngine.recordMeme(savedData.state(), "building");
                villager.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            } else {
                walkToRandom(villager, 6, 0.65D, savedData.state().ticks() + 29);
            }
        } else {
            walkToRandom(villager, 6, 0.65D, savedData.state().ticks() + 29);
        }
    }

    private static void actTrader(SidSavedData savedData, Villager villager, AgentProfile profile) {
        SocietyEngine.recordMeme(savedData.state(), "trade");
        walkToRandom(villager, 5, 0.7D, savedData.state().ticks() + 41);
    }

    private static void actGuard(SidSavedData savedData, Villager villager, AgentProfile profile) {
        SocietyEngine.recordMeme(savedData.state(), "watch");
        walkToRandom(villager, 5, 0.75D, savedData.state().ticks() + 53);
    }

    private static void actExplorer(SidSavedData savedData, Villager villager, AgentProfile profile) {
        SocietyEngine.recordMeme(savedData.state(), "map");
        walkToRandom(villager, 14, 0.85D, savedData.state().ticks() + 67);
    }

    private static void actPriest(MinecraftServer server, SidSavedData savedData, Villager villager,
                                  AgentProfile profile) {
        SocietyState state = savedData.state();
        SocietyEngine.recordMeme(state, "faith");
        AgentProfile candidate = nearestUnconverted(villager, state);
        if (candidate != null && SocietyEngine.exposeToReligion(state, candidate.id())) {
            broadcast(server, profile.name() + " preached about the Spaghetti Monster, and "
                    + candidate.name() + " was converted.");
        }
        walkToRandom(villager, 5, 0.65D, state.ticks() + 71);
    }

    private static void actOrganizer(SidSavedData savedData, Villager villager, AgentProfile profile) {
        SocietyEngine.recordMeme(savedData.state(), "assembly");
        walkToRandom(villager, 4, 0.6D, savedData.state().ticks() + 83);
    }

    private static void socialize(SidSavedData savedData, Villager villager, AgentProfile profile) {
        SocietyState state = savedData.state();
        AABB area = villager.getBoundingBox().inflate(SOCIAL_RADIUS);
        List<Villager> nearby = villager.level().getEntitiesOfClass(Villager.class, area,
                other -> other != villager
                        && other.getPersistentData().getBooleanOr(ProjectSidMod.AGENT_TAG, false));
        for (Villager other : nearby) {
            AgentProfile otherProfile = state.agents().get(other.getUUID());
            if (otherProfile == null) {
                continue;
            }
            int relation = profile.role() == otherProfile.role() ? 2 : 1;
            SocietyEngine.updateRelationship(profile, otherProfile, relation);
        }
    }

    private static void runGovernance(MinecraftServer server, SidSavedData savedData,
                                      List<AgentProfile> profiles) {
        SocietyState state = savedData.state();
        if (profiles.isEmpty()) {
            return;
        }

        if (state.activeProposal().isEmpty()) {
            AgentProfile organizer = profiles.stream()
                    .filter(profile -> profile.role() == Role.ORGANIZER)
                    .findFirst()
                    .orElse(null);
            if (organizer != null) {
                int targetRate = governanceTargetTax(state, profiles.size());
                if (targetRate != state.taxRate()
                        && SocietyEngine.proposeTaxChange(state, organizer.id(), targetRate,
                        state.ticks()).isPresent()) {
                    broadcast(server, organizer.name() + " proposed changing the tax to "
                            + targetRate + "%. Agents will vote.");
                }
            }
        }

        while (state.activeProposal().isPresent()) {
            GovernanceProposal proposal = state.activeProposal().orElseThrow();
            boolean progressed = false;
            for (AgentProfile profile : profiles) {
                if (proposal.hasVoted(profile.id())) {
                    continue;
                }
                boolean support = SocietyEngine.supportsTaxProposal(profile, state, proposal);
                SocietyEngine.VoteResult result = SocietyEngine.voteOnActiveProposal(
                        state, profile.id(), support);
                progressed = true;
                if (result == SocietyEngine.VoteResult.PASSED) {
                    broadcast(server, "Proposal #" + proposal.id() + " passed by majority. "
                            + "New tax: " + state.taxRate() + "%.");
                    break;
                }
                if (result == SocietyEngine.VoteResult.REJECTED) {
                    broadcast(server, "Proposal #" + proposal.id() + " was rejected by the assembly.");
                    break;
                }
            }
            if (!progressed) {
                break;
            }
        }
    }

    private static int governanceTargetTax(SocietyState state, int electorateSize) {
        int lowTreasury = Math.max(100, electorateSize * 150);
        int highTreasury = Math.max(400, electorateSize * 600);
        if (state.treasury() < lowTreasury && state.taxRate() < 100) {
            return Math.min(100, state.taxRate() + 5);
        }
        if (state.treasury() > highTreasury && state.taxRate() > 0) {
            return Math.max(0, state.taxRate() - 5);
        }
        return state.taxRate();
    }

    private static boolean harvestNearby(Villager villager, int radius) {
        BlockPos base = villager.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-radius, -2, -radius),
                base.offset(radius, 2, radius))) {
            BlockState blockState = villager.level().getBlockState(pos);
            Block block = blockState.getBlock();
            if (block instanceof CropBlock crop && crop.isMaxAge(blockState)) {
                if (villager.level().destroyBlock(pos, true, villager)
                        && villager.level().setBlock(pos, block.defaultBlockState(), 3)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean mineNearby(Villager villager, int radius) {
        BlockPos base = villager.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-radius, -3, -radius),
                base.offset(radius, 3, radius))) {
            BlockState blockState = villager.level().getBlockState(pos);
            if (blockState.is(Blocks.COAL_ORE) || blockState.is(Blocks.DEEPSLATE_COAL_ORE)
                    || blockState.is(Blocks.IRON_ORE) || blockState.is(Blocks.DEEPSLATE_IRON_ORE)) {
                if (villager.level().destroyBlock(pos, true, villager)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void walkToRandom(Villager villager, int radius, double speed, long salt) {
        Random random = new Random(villager.getUUID().getLeastSignificantBits() ^ salt);
        int x = villager.blockPosition().getX() + random.nextInt(radius * 2 + 1) - radius;
        int z = villager.blockPosition().getZ() + random.nextInt(radius * 2 + 1) - radius;
        int y = villager.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        villager.getNavigation().moveTo(x + 0.5D, y, z + 0.5D, speed);
    }

    private static AgentProfile nearestUnconverted(Villager villager, SocietyState state) {
        AABB area = villager.getBoundingBox().inflate(SOCIAL_RADIUS);
        Villager nearest = villager.level().getEntitiesOfClass(Villager.class, area,
                        other -> other != villager
                                && other.getPersistentData().getBooleanOr(ProjectSidMod.AGENT_TAG, false)
                                && !state.agents().getOrDefault(other.getUUID(),
                                AgentProfile.create(other.getUUID(), "unknown", "")).converted())
                .stream().findFirst().orElse(null);
        return nearest == null ? null : state.agents().get(nearest.getUUID());
    }

    private static Entity findEntity(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private static void updateName(Villager villager, AgentProfile profile) {
        villager.setCustomName(Component.literal(profile.name() + " | " + profile.role().displayName()));
        villager.setCustomNameVisible(true);
    }

    private static String speech(AgentProfile profile) {
        return profile.name() + " is thinking about " + LAST_SPEECH.getOrDefault(profile.id(), profile.goal()) + ".";
    }

    private static void broadcast(MinecraftServer server, String message) {
        server.getPlayerList().broadcastSystemMessage(Component.literal("[Project Sid] " + message), false);
    }
}
