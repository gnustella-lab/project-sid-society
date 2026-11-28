package dev.gnustella.projectsid;

import com.mojang.logging.LogUtils;
import dev.gnustella.projectsid.command.SidCommands;
import dev.gnustella.projectsid.config.SidConfig;
import dev.gnustella.projectsid.game.SidGameTests;
import dev.gnustella.projectsid.world.SidAgentManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(ProjectSidMod.MODID)
public final class ProjectSidMod {
    public static final String MODID = "projectsid";
    public static final String AGENT_TAG = "ProjectSidAgent";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ProjectSidMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.LOCAL, SidConfig.SPEC);
        SidGameTests.TEST_FUNCTIONS.register(modEventBus);
        NeoForge.EVENT_BUS.register(SidCommands.class);
        NeoForge.EVENT_BUS.register(SidAgentManager.class);
        LOGGER.info("Project Sid Society loaded: multi-agent villagers are available");
    }
}
