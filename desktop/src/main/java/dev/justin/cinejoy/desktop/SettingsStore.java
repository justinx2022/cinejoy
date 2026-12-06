package dev.justin.cinejoy.desktop;

import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Persists desktop playback settings as a JSON object in the same directory
 * as {@link SourceStore}. Currently only {@code networkCachingSeconds}
 * (range 0..120, default 2).
 */
public final class SettingsStore {

    private static final String KEY_NETWORK_CACHING_SECONDS = "networkCachingSeconds";
    private static final int DEFAULT_NETWORK_CACHING_SECONDS = 2;
    private static final int MIN_NETWORK_CACHING_SECONDS = 0;
    private static final int MAX_NETWORK_CACHING_SECONDS = 120;

    private final Path file;

    public SettingsStore() {
        this.file = SourceStore.dataDirectory().resolve("settings.json");
    }

    public int getNetworkCachingSeconds() {
        if (!Files.exists(file)) {
            return DEFAULT_NETWORK_CACHING_SECONDS;
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            JSONObject obj = new JSONObject(text);
            int value = obj.optInt(KEY_NETWORK_CACHING_SECONDS, DEFAULT_NETWORK_CACHING_SECONDS);
            return clamp(value);
        } catch (IOException | RuntimeException e) {
            return DEFAULT_NETWORK_CACHING_SECONDS;
        }
    }

    public void setNetworkCachingSeconds(int seconds) {
        JSONObject obj = new JSONObject();
        obj.put(KEY_NETWORK_CACHING_SECONDS, clamp(seconds));
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, obj.toString(2), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("CineJoy: could not save settings: " + e.getMessage());
        }
    }

    private static int clamp(int seconds) {
        return Math.max(MIN_NETWORK_CACHING_SECONDS, Math.min(MAX_NETWORK_CACHING_SECONDS, seconds));
    }
}
