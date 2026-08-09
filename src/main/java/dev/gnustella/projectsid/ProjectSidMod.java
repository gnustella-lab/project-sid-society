package dev.gnustella.projectsid;

import com.mojang.logging.LogUtils;
import dev.gnustella.projectsid.command.SidCommands;
import dev.gnustella.projectsid.config.SidConfig;
import dev.gnustella.projectsid.world.SidAgentManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(ProjectSidMod.MODID)
public final class ProjectSidMod {
    public static final String MODID = "projectsid";
    public static final String AGENT_TAG = "ProjectSidAgent";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ProjectSidMod(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.COMMON, SidConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(SidCommands.class);
        MinecraftForge.EVENT_BUS.register(SidAgentManager.class);
        LOGGER.info("Project Sid Society loaded: multi-agent villagers are available");
    }
}
