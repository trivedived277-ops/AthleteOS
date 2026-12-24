package com.athleteos.service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

/** Shared ranking policy for seeded and existing timed/low-score metrics.
 * Free-form metrics default to higher-is-better; duration alone is not enough
 * (a plank hold and a race time have opposite semantics). */
public final class MetricRanking {
    private static final Set<String> LOWER = Set.of(
        "100m sprint", "30m sprint time", "20m sprint time", "shuttle footwork time",
        "bowling economy", "10km cycling time", "5km endurance pace",
        "kumite reaction time", "agility t-test", "100m freestyle time",
        "50m freestyle time", "400m freestyle time", "unforced errors per set"
    );
    private MetricRanking() {}
    public static boolean lowerIsBetter(String name) {
        return LOWER.contains(normalize(name));
    }
    static String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }
    public static int compare(String metric, BigDecimal a, BigDecimal b) {
        return lowerIsBetter(metric) ? a.compareTo(b) : b.compareTo(a);
    }
}
