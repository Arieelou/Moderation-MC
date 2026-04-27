package fr.hyzaria.hyzariamod.model;

import java.util.UUID;

public record GuiContext(
        String type,
        UUID targetUuid,
        int page,
        String extra
) {
}
