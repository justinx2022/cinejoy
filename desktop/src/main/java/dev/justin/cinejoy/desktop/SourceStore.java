package dev.justin.cinejoy.desktop;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Persists the user's media sources as a JSON array, using exactly the same
 * key shape ({@code id}, {@code name}, {@code url}) as the Android app's
 * SourceRepository so the file can be copied between devices.
 *
 * <p>Storage location: {@code %APPDATA%/CineJoy/sources.json} on Windows,
 * else {@code ~/.cinejoy/sources.json}.</p>
 */
public final class SourceStore {

    /** One user-added media source. */
    public static final class Source {
        private final String id;
        private final String name;
        private final String url;

        public Source(String id, String name, String url) {
            this.id = id;
            this.name = name;
            this.url = url;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public String getUrl() {
            return url;
        }
    }

    private final Path file;

    public SourceStore() {
        this.file = dataDirectory().resolve("sources.json");
    }

    /** Returns the directory where CineJoy keeps its desktop data files. */
    public static Path dataDirectory() {
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return Paths.get(appData, "CineJoy");
        }
        return Paths.get(System.getProperty("user.home"), ".cinejoy");
    }

    public Path getFile() {
        return file;
    }

    /** Loads all sources; returns an empty list if the file is missing or corrupt. */
    public List<Source> load() {
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            JSONArray array = new JSONArray(text);
            List<Source> sources = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) {
                    continue;
                }
                String id = obj.optString("id", UUID.randomUUID().toString());
                String name = obj.optString("name", "");
                String url = obj.optString("url", "");
                if (url.isBlank()) {
                    continue;
                }
                sources.add(new Source(id, name, url));
            }
            return sources;
        } catch (IOException | RuntimeException e) {
            return new ArrayList<>();
        }
    }

    /** Adds a new source with a generated UUID id and persists it. */
    public Source add(String name, String url) {
        List<Source> sources = load();
        Source source = new Source(UUID.randomUUID().toString(), name, url);
        sources.add(source);
        save(sources);
        return source;
    }

    /** Removes the source with the given id and persists the change. */
    public void remove(String id) {
        List<Source> sources = load();
        List<Source> remaining = new ArrayList<>();
        for (Source source : sources) {
            if (!source.getId().equals(id)) {
                remaining.add(source);
            }
        }
        save(remaining);
    }

    /** Saves the full list of sources. */
    public void save(List<Source> sources) {
        JSONArray array = new JSONArray();
        for (Source source : sources) {
            JSONObject obj = new JSONObject();
            obj.put("id", source.getId());
            obj.put("name", source.getName());
            obj.put("url", source.getUrl());
            array.put(obj);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, array.toString(2), StandardCharsets.UTF_8);
        } catch (IOException e) {
            // Best effort; UI keeps working with in-memory state.
            System.err.println("CineJoy: could not save sources: " + e.getMessage());
        }
    }
}
