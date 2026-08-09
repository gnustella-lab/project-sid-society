package dev.gnustella.projectsid.ai;

import dev.gnustella.projectsid.ProjectSidMod;
import dev.gnustella.projectsid.config.SidConfig;
import dev.gnustella.projectsid.sim.Role;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class OpenAiCompatiblePlanner implements SidPlanner {
    private static final Pattern CONTENT = Pattern.compile("\\\"content\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"");
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    @Override
    public CompletableFuture<AgentPlan> plan(AgentSnapshot snapshot) {
        AgentPlan fallback = new RuleBasedPlanner().plan(snapshot).join();
        String endpoint = SidConfig.LLM_ENDPOINT.get();
        String model = SidConfig.LLM_MODEL.get();
        String apiKey = System.getenv("SID_API_KEY");
        String requestBody = requestBody(snapshot, model);

        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofMillis(SidConfig.LLM_TIMEOUT_MS.get()))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "ProjectSidSociety")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody));
            if (apiKey != null && !apiKey.isBlank()) {
                builder.header("Authorization", "Bearer " + apiKey);
            }
            return client.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString())
                    .thenApply(response -> {
                        if (response.statusCode() < 200 || response.statusCode() >= 300) {
                            throw new IllegalStateException("LLM HTTP " + response.statusCode());
                        }
                        return parsePlan(response.body(), fallback);
                    })
                    .exceptionally(error -> {
                        ProjectSidMod.LOGGER.debug("Planejador remoto indisponível, usando fallback: {}",
                                error.getMessage());
                        return fallback;
                    });
        } catch (RuntimeException invalidRequest) {
            ProjectSidMod.LOGGER.debug("Configuração LLM inválida, usando fallback: {}", invalidRequest.getMessage());
            return CompletableFuture.completedFuture(fallback);
        }
    }

    private static String requestBody(AgentSnapshot snapshot, String model) {
        String system = "Você é um aldeão autônomo em uma sociedade persistente no Minecraft. "
                + "Escolha uma ação cooperativa e curta. Não escreva raciocínio privado. "
                + "Responda exatamente em linhas ROLE=, GOAL=, SAY=, MEME= e PREACH=. "
                + "ROLE deve ser FARMER, MINER, BUILDER, TRADER, GUARD, EXPLORER, PRIEST ou ORGANIZER.";
        String user = "name=" + snapshot.name() + "\n"
                + "personality=" + snapshot.personality() + "\n"
                + "current_role=" + snapshot.role() + "\n"
                + "current_goal=" + snapshot.goal() + "\n"
                + "tax_rate=" + snapshot.taxRate() + "\n"
                + "known_memes=" + snapshot.memes().keySet();
        return "{\"model\":\"" + escape(model) + "\",\"temperature\":0.4,"
                + "\"max_tokens\":120,\"messages\":[{\"role\":\"system\",\"content\":\""
                + escape(system) + "\"},{\"role\":\"user\",\"content\":\"" + escape(user) + "\"}]}";
    }

    private static AgentPlan parsePlan(String response, AgentPlan fallback) {
        Matcher matcher = CONTENT.matcher(response);
        if (!matcher.find()) {
            return fallback;
        }
        String content = unescape(matcher.group(1));
        String role = null;
        String goal = null;
        String say = null;
        String meme = null;
        boolean preach = false;
        for (String line : content.split("\\R")) {
            int separator = line.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            String key = line.substring(0, separator).trim().toUpperCase(Locale.ROOT);
            String value = line.substring(separator + 1).trim();
            switch (key) {
                case "ROLE" -> role = value;
                case "GOAL" -> goal = value;
                case "SAY" -> say = value;
                case "MEME" -> meme = value;
                case "PREACH" -> preach = Boolean.parseBoolean(value);
                default -> {
                }
            }
        }
        return new AgentPlan(role == null ? fallback.role() : Role.fromName(role),
                goal == null ? fallback.goal() : goal,
                say == null ? fallback.speech() : say,
                meme == null ? fallback.meme() : meme,
                preach);
    }

    private static String escape(String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (char character : value.toCharArray()) {
            switch (character) {
                case '\\' -> escaped.append("\\\\");
                case '"' -> escaped.append("\\\"");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.toString();
    }

    private static String unescape(String value) {
        return value.replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
    }
}
