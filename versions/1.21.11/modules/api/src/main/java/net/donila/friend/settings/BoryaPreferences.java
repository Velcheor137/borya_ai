package net.donila.friend.settings;

import net.donila.friend.mind.Settings;

/** Player-facing behaviour flags already stored in mcfriend.json. */
public final class BoryaPreferences {
    private static final double[] HEARING = {4, 8, 16, 32, 64};

    private BoryaPreferences() {
    }

    public static String hearingText() {
        double value = Settings.get().hearingRange;
        if (value == Math.rint(value)) return Long.toString(Math.round(value));
        return Double.toString(value);
    }

    public static void cycleHearing() {
        Settings settings = Settings.get();
        double current = settings.hearingRange;
        double next = HEARING[0];
        for (double step : HEARING) {
            if (current < step - 0.01) {
                next = step;
                break;
            }
        }
        settings.hearingRange = next;
        settings.save();
    }

    public static boolean explain() {
        return Settings.get().explain;
    }

    public static void toggleExplain() {
        Settings settings = Settings.get();
        settings.explain = !settings.explain;
        settings.save();
    }

    public static boolean showPaths() {
        return Settings.get().showPaths;
    }

    public static void togglePaths() {
        Settings settings = Settings.get();
        settings.showPaths = !settings.showPaths;
        settings.save();
    }

    public static boolean goals() {
        return Settings.get().goals;
    }

    public static void toggleGoals() {
        Settings settings = Settings.get();
        settings.goals = !settings.goals;
        settings.save();
    }

    public static boolean voice() {
        return Settings.get().voice;
    }

    public static void toggleVoice() {
        Settings settings = Settings.get();
        settings.voice = !settings.voice;
        settings.save();
    }

    public static boolean lay() {
        return Settings.get().lay;
    }

    public static void toggleLay() {
        Settings settings = Settings.get();
        settings.lay = !settings.lay;
        settings.save();
    }
}
