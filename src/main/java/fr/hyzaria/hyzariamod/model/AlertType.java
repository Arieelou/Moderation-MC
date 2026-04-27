package fr.hyzaria.hyzariamod.model;

public enum AlertType {
    CPS("hyzariamod.alerts.cps"),
    SPAM("hyzariamod.alerts.spam"),
    COMMAND("hyzariamod.alerts.command"),
    FROZEN_DISCONNECT("hyzariamod.alerts"),
    STAFFMODE_ENABLED("hyzariamod.alerts"),
    STAFFMODE_DISABLED("hyzariamod.alerts"),
    VANISH_ENABLED("hyzariamod.alerts"),
    VANISH_DISABLED("hyzariamod.alerts"),
    MULTIPLE_WARNINGS("hyzariamod.alerts");

    private final String permission;

    AlertType(String permission) {
        this.permission = permission;
    }

    public String permission() {
        return permission;
    }
}
