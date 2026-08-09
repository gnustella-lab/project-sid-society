package dev.gnustella.projectsid.sim;

import java.util.Locale;

public enum Role {
    FARMER("Fazendeiro", "cultivar alimentos e cuidar dos animais"),
    MINER("Minerador", "procurar minério e manter a infraestrutura subterrânea"),
    BUILDER("Construtor", "erguer estruturas úteis para a comunidade"),
    TRADER("Comerciante", "conectar pessoas e facilitar trocas"),
    GUARD("Guardião", "proteger a aldeia e observar ameaças"),
    EXPLORER("Explorador", "mapear o território e encontrar recursos"),
    PRIEST("Sacerdote", "compartilhar crenças e rituais comunitários"),
    ORGANIZER("Organizador", "propor leis, reuniões e projetos coletivos");

    private final String displayName;
    private final String defaultGoal;

    Role(String displayName, String defaultGoal) {
        this.displayName = displayName;
        this.defaultGoal = defaultGoal;
    }

    public String displayName() {
        return displayName;
    }

    public String defaultGoal() {
        return defaultGoal;
    }

    public static Role fromName(String value) {
        if (value == null) {
            return EXPLORER;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (Role role : values()) {
            if (role.name().toLowerCase(Locale.ROOT).equals(normalized)
                    || role.displayName.toLowerCase(Locale.ROOT).equals(normalized)) {
                return role;
            }
        }
        return EXPLORER;
    }
}
