package dev.gnustella.projectsid.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.gnustella.projectsid.sim.AgentProfile;
import dev.gnustella.projectsid.sim.GovernanceProposal;
import dev.gnustella.projectsid.sim.Role;
import dev.gnustella.projectsid.sim.SocietyEngine;
import dev.gnustella.projectsid.sim.SocietyState;
import dev.gnustella.projectsid.world.SidAgentManager;
import dev.gnustella.projectsid.world.SidSavedData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class SidCommands {
    private SidCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(root());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> root() {
        return Commands.literal("sid")
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("list").executes(context -> list(context.getSource())))
                .then(Commands.literal("constitution").executes(context -> constitution(context.getSource())))
                .then(Commands.literal("governance").executes(context -> governance(context.getSource())))
                .then(admin(Commands.literal("start").executes(context -> setRunning(context.getSource(), true))))
                .then(admin(Commands.literal("stop").executes(context -> setRunning(context.getSource(), false))))
                .then(admin(Commands.literal("seed").executes(context -> seed(context.getSource()))))
                .then(admin(Commands.literal("clear").executes(context -> clear(context.getSource()))))
                .then(admin(spawnCommand()))
                .then(admin(taxCommand()))
                .then(admin(proposeCommand()))
                .then(admin(memeCommand()))
                .then(admin(convertCommand()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> spawnCommand() {
        return Commands.literal("spawn")
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(context -> spawn(context.getSource(),
                                StringArgumentType.getString(context, "name"), null))
                        .then(Commands.argument("role", StringArgumentType.word())
                                .executes(context -> spawn(context.getSource(),
                                        StringArgumentType.getString(context, "name"),
                                        StringArgumentType.getString(context, "role")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> taxCommand() {
        return Commands.literal("tax")
                .then(Commands.literal("set")
                        .then(Commands.argument("rate", IntegerArgumentType.integer(0, 100))
                                .executes(context -> setTax(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "rate")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> proposeCommand() {
        return Commands.literal("propose")
                .then(Commands.literal("tax")
                        .then(Commands.argument("rate", IntegerArgumentType.integer(0, 100))
                                .executes(context -> proposeTax(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "rate")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> memeCommand() {
        return Commands.literal("meme")
                .then(Commands.argument("topic", StringArgumentType.greedyString())
                        .executes(context -> recordMeme(context.getSource(),
                                StringArgumentType.getString(context, "topic"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> convertCommand() {
        return Commands.literal("convert")
                .then(Commands.argument("agent", StringArgumentType.word())
                        .executes(context -> convert(context.getSource(),
                                StringArgumentType.getString(context, "agent"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(LiteralArgumentBuilder<CommandSourceStack> command) {
        return command.requires(source -> source.permissions()
                .hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)));
    }

    private static int status(CommandSourceStack source) {
        SocietyState state = data(source).state();
        source.sendSuccess(() -> Component.literal("[Project Sid] " + SidAgentManager.describe(state)), false);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        SocietyState state = data(source).state();
        source.sendSuccess(() -> Component.literal("[Project Sid] registered agents: " + state.agents().size()), false);
        int shown = 0;
        for (AgentProfile profile : state.profiles()) {
            if (shown++ >= 20) {
                source.sendSuccess(() -> Component.literal("... and more agents"), false);
                break;
            }
            source.sendSuccess(() -> Component.literal("• " + profile.name() + " | "
                    + profile.role().displayName() + " | relationships=" + profile.relationships().size()
                    + " | contribution=" + profile.contribution()), false);
        }
        return 1;
    }

    private static int constitution(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("[Project Sid] Constitution: "
                + data(source).state().constitution()), false);
        return 1;
    }

    private static int governance(CommandSourceStack source) {
        SocietyState state = data(source).state();
        GovernanceProposal proposal = state.activeProposal().orElse(null);
        if (proposal == null) {
            source.sendSuccess(() -> Component.literal("[Project Sid] no active proposal."), false);
            return 1;
        }
        source.sendSuccess(() -> Component.literal("[Project Sid] proposal #" + proposal.id() + ": "
                + proposal.title() + " | votes for=" + proposal.votesFor()
                + " | against=" + proposal.votesAgainst() + " | electorate=" + state.agents().size()), false);
        return 1;
    }

    private static int setRunning(CommandSourceStack source, boolean running) {
        SidSavedData data = data(source);
        data.state().setRunning(running);
        data.setDirty();
        source.sendSuccess(() -> Component.literal("[Project Sid] society "
                + (running ? "started" : "paused") + "."), true);
        return 1;
    }

    private static int seed(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }
        ServerLevel level = player.level();
        if (level.dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.literal("The global society uses the Overworld. Run /sid seed there."));
            return 0;
        }
        if (!SidSavedData.get(level).state().agents().isEmpty()) {
            source.sendFailure(Component.literal("The society has already been seeded; use /sid clear before seeding again."));
            return 0;
        }
        BlockPos origin = player.blockPosition();
        String[][] seeds = {
                {"Mara", "FARMER", "crops animals community"},
                {"Oren", "MINER", "ore caves mining"},
                {"Bia", "BUILDER", "construction bridges"},
                {"Teo", "TRADER", "market trade social"},
                {"Nina", "GUARD", "protect defend"},
                {"Kai", "EXPLORER", "curious map territory"},
                {"Lia", "PRIEST", "faith religion"},
                {"Sol", "ORGANIZER", "law vote assembly"}
        };
        int spawned = 0;
        for (int index = 0; index < seeds.length; index++) {
            int dx = index % 4 - 1;
            int dz = index / 4 - 1;
            if (SidAgentManager.spawnAgent(level, origin.offset(dx * 3, 0, dz * 3),
                    seeds[index][0], seeds[index][2], Role.fromName(seeds[index][1])).isPresent()) {
                spawned++;
            }
        }
        SidSavedData.get(level).state().setRunning(true);
        SidSavedData.get(level).setDirty();
        int count = spawned;
        source.sendSuccess(() -> Component.literal("[Project Sid] " + count
                + " agents seeded. The society is now active."), true);
        return spawned;
    }

    private static int spawn(CommandSourceStack source, String name, String roleName) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }
        if (player.level().dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.literal("The global society uses the Overworld. Run /sid spawn there."));
            return 0;
        }
        Role role = roleName == null ? null : Role.fromName(roleName);
        return SidAgentManager.spawnAgent(player.level(), player.blockPosition(), name,
                        role == null ? "curious and social" : role.defaultGoal(), role)
                .map(profile -> {
                    source.sendSuccess(() -> Component.literal("[Project Sid] " + profile.name()
                            + " was spawned as a " + profile.role().displayName() + "."), true);
                    return 1;
                }).orElseGet(() -> {
                    source.sendFailure(Component.literal("Could not create the agent."));
                    return 0;
                });
    }

    private static int setTax(CommandSourceStack source, int rate) {
        SidSavedData data = data(source);
        SocietyEngine.setTaxRate(data.state(), rate);
        data.setDirty();
        source.sendSuccess(() -> Component.literal("[Project Sid] tax changed to "
                + data.state().taxRate() + "%."), true);
        return 1;
    }

    private static int proposeTax(CommandSourceStack source, int rate) {
        SidSavedData data = data(source);
        AgentProfile proposer = data.state().profiles().stream()
                .filter(profile -> profile.role() == Role.ORGANIZER)
                .findFirst()
                .orElseGet(() -> data.state().profiles().stream().findFirst().orElse(null));
        if (proposer == null) {
            source.sendFailure(Component.literal("No registered agents can propose a law."));
            return 0;
        }
        return SocietyEngine.proposeTaxChange(data.state(), proposer.id(), rate, data.state().ticks())
                .map(proposal -> {
                    data.setDirty();
                    source.sendSuccess(() -> Component.literal("[Project Sid] " + proposer.name()
                            + " proposed a " + proposal.proposedTaxRate()
                            + "% tax. Agents will vote at the next assembly."), true);
                    return 1;
                })
                .orElseGet(() -> {
                    source.sendFailure(Component.literal("An active proposal already exists or the society cannot vote."));
                    return 0;
                });
    }

    private static int recordMeme(CommandSourceStack source, String topic) {
        SidSavedData data = data(source);
        SocietyEngine.recordMeme(data.state(), topic);
        data.setDirty();
        source.sendSuccess(() -> Component.literal("[Project Sid] meme recorded: " + topic), true);
        return 1;
    }

    private static int convert(CommandSourceStack source, String name) {
        SidSavedData data = data(source);
        AgentProfile profile = data.state().profiles().stream()
                .filter(agent -> agent.name().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (profile == null || !SocietyEngine.exposeToReligion(data.state(), profile.id())) {
            source.sendFailure(Component.literal("Agent not found or already converted."));
            return 0;
        }
        data.setDirty();
        source.sendSuccess(() -> Component.literal("[Project Sid] " + profile.name()
                + " accepted the Spaghetti faith."), true);
        return 1;
    }

    private static int clear(CommandSourceStack source) {
        int removed = SidAgentManager.removeAllAgents(source.getServer().overworld());
        source.sendSuccess(() -> Component.literal("[Project Sid] " + removed
                + " agents removed and the society was cleared."), true);
        return removed;
    }

    private static SidSavedData data(CommandSourceStack source) {
        return SidSavedData.get(source.getServer().overworld());
    }
}
