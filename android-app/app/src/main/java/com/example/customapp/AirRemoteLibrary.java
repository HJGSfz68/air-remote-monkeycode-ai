package com.example.customapp;

import android.content.Context;
import android.hardware.ConsumerIrManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class AirRemoteLibrary {
    enum Command {
        POWER("开/关"),
        QUICK_COOL("制冷"),
        QUICK_HEAT("制热"),
        MODE("模式"),
        FAN("风量"),
        TEMP_UP("温度 +"),
        TEMP_DOWN("温度 -"),
        VERTICAL_SWING("上下风"),
        HORIZONTAL_SWING("左右风");

        final String label;

        Command(String label) {
            this.label = label;
        }
    }

    static final class CodeSet {
        final String name;
        final int frequency;
        private final Map<Command, int[]> patterns;

        CodeSet(String name, int frequency, Map<Command, int[]> patterns) {
            this.name = "Flipper-" + name;
            this.frequency = frequency;
            this.patterns = patterns;
        }

        boolean has(Command command) {
            return patterns.containsKey(command);
        }

        int[] pattern(Command command) {
            return patterns.get(command);
        }
    }

    private AirRemoteLibrary() {
    }

    static List<CodeSet> load(Context context) {
        List<CodeSet> codeSets = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open("flipper_ac_raw.tsv")))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty() || line.trim().startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length != 11) {
                    continue;
                }
                try {
                    EnumMap<Command, int[]> patterns = new EnumMap<>(Command.class);
                    put(patterns, Command.POWER, parts[2]);
                    put(patterns, Command.QUICK_COOL, parts[3]);
                    put(patterns, Command.QUICK_HEAT, parts[4]);
                    put(patterns, Command.MODE, parts[5]);
                    put(patterns, Command.FAN, parts[6]);
                    put(patterns, Command.TEMP_UP, parts[7]);
                    put(patterns, Command.TEMP_DOWN, parts[8]);
                    put(patterns, Command.VERTICAL_SWING, parts[9]);
                    put(patterns, Command.HORIZONTAL_SWING, parts[10]);
                    if (patterns.containsKey(Command.POWER)) {
                        codeSets.add(new CodeSet(parts[0].trim(), Integer.parseInt(parts[1].trim()), patterns));
                    }
                } catch (NumberFormatException ignored) {
                    // Keep loading after malformed third-party records.
                }
            }
        } catch (IOException ignored) {
        }
        return codeSets;
    }

    static int findByName(List<CodeSet> codeSets, String name) {
        if (name != null) {
            for (int i = 0; i < codeSets.size(); i++) {
                if (name.equals(codeSets.get(i).name)) {
                    return i;
                }
            }
        }
        return -1;
    }

    static boolean transmit(Context context, CodeSet codeSet, Command command) {
        ConsumerIrManager manager = (ConsumerIrManager) context.getSystemService(Context.CONSUMER_IR_SERVICE);
        int[] pattern = codeSet.pattern(command);
        if (manager == null || !manager.hasIrEmitter() || pattern == null) {
            return false;
        }
        try {
            manager.transmit(codeSet.frequency, pattern);
            return true;
        } catch (IllegalArgumentException | UnsupportedOperationException ignored) {
            return false;
        }
    }

    private static void put(EnumMap<Command, int[]> patterns, Command command, String data) {
        data = data.trim();
        if (data.isEmpty()) {
            return;
        }
        String[] tokens = data.split(" ");
        int[] pattern = new int[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            pattern[i] = Integer.parseInt(tokens[i]);
        }
        patterns.put(command, pattern);
    }
}
