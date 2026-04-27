package fr.hyzaria.hyzariamod.model;

import java.util.List;

public record CpsSnapshot(
        int currentLeft,
        int currentRight,
        int currentTotal,
        double average,
        int maximum,
        List<Integer> sessionHistory
) {
}
