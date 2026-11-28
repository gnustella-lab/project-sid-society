package dev.gnustella.projectsid.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SidConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue LLM_ENABLED = BUILDER
            .comment("Enable remote OpenAI-compatible planning; false uses the local planner.")
            .define("llm.enabled", false);
    public static final ModConfigSpec.ConfigValue<String> LLM_ENDPOINT = BUILDER
            .comment("Chat completions endpoint, for example http://127.0.0.1:11434/v1/chat/completions")
            .define("llm.endpoint", "http://127.0.0.1:11434/v1/chat/completions");
    public static final ModConfigSpec.ConfigValue<String> LLM_MODEL = BUILDER
            .comment("Remote or local model that chooses the next goals")
            .define("llm.model", "llama3.1:8b");
    public static final ModConfigSpec.IntValue LLM_TIMEOUT_MS = BUILDER
            .comment("Timeout per decision without blocking the server thread")
            .defineInRange("llm.timeoutMs", 5000, 500, 60000);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private SidConfig() {
    }
}
