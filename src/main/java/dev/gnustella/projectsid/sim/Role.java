package dev.gnustella.projectsid.sim;

import java.util.Locale;

public enum Role {
    FARMER("Farmer", "grow food and care for animals"),
    MINER("Miner", "search for ore and maintain underground infrastructure"),
    BUILDER("Builder", "build useful structures for the community"),
    TRADER("Trader", "connect people and facilitate trades"),
    GUARD("Guard", "protect the village and watch for threats"),
    EXPLORER("Explorer", "map the territory and find resources"),
    PRIEST("Priest", "share beliefs and community rituals"),
    ORGANIZER("Organizer", "propose laws, meetings, and community projects");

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
