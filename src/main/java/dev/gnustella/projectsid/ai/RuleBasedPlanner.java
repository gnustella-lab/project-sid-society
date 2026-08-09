package dev.gnustella.projectsid.ai;

import dev.gnustella.projectsid.sim.Role;

import java.util.concurrent.CompletableFuture;

public final class RuleBasedPlanner implements SidPlanner {
    @Override
    public CompletableFuture<AgentPlan> plan(AgentSnapshot snapshot) {
        Role role = Role.fromName(snapshot.role());
        String speech = switch (role) {
            case FARMER -> "Vou cuidar das colheitas para a aldeia.";
            case MINER -> "Vou procurar minério e trazer recursos.";
            case BUILDER -> "Vou melhorar a infraestrutura comum.";
            case TRADER -> "Vou aproximar os moradores e facilitar trocas.";
            case GUARD -> "Vou observar os arredores e proteger a comunidade.";
            case EXPLORER -> "Vou mapear o território e voltar com descobertas.";
            case PRIEST -> "Vou compartilhar uma história sobre a fé do Espaguete.";
            case ORGANIZER -> "Vou convocar uma assembleia para discutir a lei.";
        };
        String meme = switch (role) {
            case FARMER -> "harvest";
            case MINER -> "ore";
            case BUILDER -> "building";
            case TRADER -> "trade";
            case GUARD -> "watch";
            case EXPLORER -> "map";
            case PRIEST -> "faith";
            case ORGANIZER -> "assembly";
        };
        return CompletableFuture.completedFuture(new AgentPlan(role, role.defaultGoal(), speech,
                meme, role == Role.PRIEST));
    }
}
