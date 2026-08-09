package dev.gnustella.projectsid.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class SidConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue LLM_ENABLED = BUILDER
            .comment("Enable remote OpenAI-compatible planning; false uses the local planner.")
            .define("llm.enabled", false);
    public static final ForgeConfigSpec.ConfigValue<String> LLM_ENDPOINT = BUILDER
            .comment("Chat completions endpoint, for example http://127.0.0.1:11434/v1/chat/completions")
            .define("llm.endpoint", "http://127.0.0.1:11434/v1/chat/completions");
    public static final ForgeConfigSpec.ConfigValue<String> LLM_MODEL = BUILDER
            .comment("Remote or local model that chooses the next goals")
            .define("llm.model", "llama3.1:8b");
    public static final ForgeConfigSpec.IntValue LLM_TIMEOUT_MS = BUILDER
            .comment("Timeout per decision without blocking the server thread")
            .defineInRange("llm.timeoutMs", 5000, 500, 60000);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private SidConfig() {
    }
}
