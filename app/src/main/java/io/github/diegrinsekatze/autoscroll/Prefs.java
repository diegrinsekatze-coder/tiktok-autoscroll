package io.github.diegrinsekatze.autoscroll;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String ENABLED = "enabled";
    static final String INTERVAL = "interval";        // Sekunden
    static final String JITTER = "jitter";            // ±20 %
    static final String OVERLAY = "overlay";
    static final String RESET_ON_MANUAL = "reset_on_manual";
    static final String X = "overlay_x";
    static final String Y = "overlay_y";

    static final int DEFAULT_INTERVAL = 15;
    static final int MIN_INTERVAL = 2;
    static final int MAX_INTERVAL = 120;

    private Prefs() {
    }

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }
}
