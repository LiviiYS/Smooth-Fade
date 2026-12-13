package smoothfade.light;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

public final class FadeSetting {

    static final int MIN_HALVES = 2;

    static final int MAX_HALVES = 8;

    private static final int DEFAULT_HALVES = 3;

    private static boolean enabled = true;

    private static int stepHalves = DEFAULT_HALVES;

    private static File settingsFile;

    private FadeSetting() {
    }

    public static void loadSettings(File dir) {
        settingsFile = new File(dir, "smoothfade.txt");
        if (!settingsFile.isFile()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(settingsFile))) {
            String state = reader.readLine();
            if (state != null) {
                enabled = !state.trim().equals("off");
            }
            String step = reader.readLine();
            if (step != null) {
                stepHalves = readStep(step.trim());
            }
        } catch (IOException failed) {
            logFailure("load", failed);
        }
    }

    static void saveSettings() {
        if (settingsFile == null) {
            return;
        }
        try (PrintWriter writer = new PrintWriter(new FileWriter(settingsFile))) {
            writer.println(enabled ? "on" : "off");
            writer.println(stepText(stepHalves));
        } catch (IOException failed) {
            logFailure("save", failed);
        }
    }

    private static void logFailure(String action, IOException failed) {
        String message = failed.getMessage();
        System.err.println("[SmoothFade] settings " + action + " failed: " + settingsFile + " ("
                + (message == null ? failed.getClass().getSimpleName() : message) + ")");
    }

    static String stepText(int halves) {
        return halves / 2 + (halves % 2 == 0 ? ".0" : ".5");
    }

    public static boolean enabled() {
        return enabled;
    }

    static int stepHalves() {
        return stepHalves;
    }

    static void setStepHalves(int halves) {
        stepHalves = clamp(halves);
    }

    public static boolean toggle() {
        enabled = !enabled;
        saveSettings();
        return enabled;
    }

    private static int readStep(String line) {
        try {
            return clamp((int) Math.round(Double.parseDouble(line) * 2.0D));
        } catch (NumberFormatException invalid) {
            return stepHalves;
        }
    }

    private static int clamp(int halves) {
        return halves < MIN_HALVES ? MIN_HALVES : (halves > MAX_HALVES ? MAX_HALVES : halves);
    }
}
