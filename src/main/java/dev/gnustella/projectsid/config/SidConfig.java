package dev.gnustella.projectsid.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class SidConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue LLM_ENABLED = BUILDER
            .comment("Ativa planejamento remoto OpenAI-compatible; false usa o planejador local.")
            .define("llm.enabled", false);
    public static final ForgeConfigSpec.ConfigValue<String> LLM_ENDPOINT = BUILDER
            .comment("Endpoint de chat completions, por exemplo http://127.0.0.1:11434/v1/chat/completions")
            .define("llm.endpoint", "http://127.0.0.1:11434/v1/chat/completions");
    public static final ForgeConfigSpec.ConfigValue<String> LLM_MODEL = BUILDER
            .comment("Modelo remoto ou local que decide os próximos objetivos")
            .define("llm.model", "llama3.1:8b");
    public static final ForgeConfigSpec.IntValue LLM_TIMEOUT_MS = BUILDER
            .comment("Timeout por decisão, sem bloquear a thread do servidor")
            .defineInRange("llm.timeoutMs", 5000, 500, 60000);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private SidConfig() {
    }
}
