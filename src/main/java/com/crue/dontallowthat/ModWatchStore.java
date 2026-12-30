package com.crue.dontallowthat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModInfo;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;

public final class ModWatchStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<WatchEntry> ENTRIES = new ArrayList<>();
    private static final List<Match> MATCHES = new ArrayList<>();

    private ModWatchStore() {
    }

    public static Path watchlistPath() {
        return FMLPaths.CONFIGDIR.get().resolve("dontallowthat-watchlist.json");
    }

    public static synchronized void reload() {
        ENTRIES.clear();
        MATCHES.clear();

        Path path = watchlistPath();
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.writeString(path, "[]", StandardCharsets.UTF_8);
            }

            WatchEntry[] entries = GSON.fromJson(
                    Files.readString(path, StandardCharsets.UTF_8),
                    WatchEntry[].class);
            if (entries != null) {
                for (WatchEntry entry : entries) {
                    if (entry != null
                            && entry.modId != null
                            && !entry.modId.isBlank()) {
                        entry.modId = entry.modId.trim();
                        entry.severity = normalizeSeverity(entry.severity);
                        ENTRIES.add(entry);
                    }
                }
            }
        } catch (JsonParseException | IOException exception) {
            Dontallowthat.LOGGER.error("Could not load ModWatch watchlist {}", path, exception);
        }
    }

    public static synchronized void scanLoadedMods() {
        MATCHES.clear();
        ModList modList = ModList.get();
        if (modList == null) {
            return;
        }

        for (IModInfo modInfo : modList.getMods()) {
            for (WatchEntry entry : ENTRIES) {
                if (!entry.modId.equals(modInfo.getModId())) {
                    continue;
                }
                if (!versionMatches(entry, modInfo.getVersion())) {
                    continue;
                }

                String reason = entry.reason == null || entry.reason.isBlank()
                        ? "This mod is on the dontallowthat watchlist."
                        : entry.reason;
                MATCHES.add(new Match(
                        modInfo.getModId(),
                        modInfo.getDisplayName(),
                        modInfo.getVersion().toString(),
                        entry.severity,
                        reason));
            }
        }
    }

    public static synchronized void addToBlacklist(String modId, String reason) {
        String normalizedId = modId == null ? "" : modId.trim();
        if (normalizedId.isEmpty()) {
            return;
        }

        boolean found = false;
        for (WatchEntry entry : ENTRIES) {
            if (entry.modId.equals(normalizedId)) {
                entry.reason = reason == null ? "" : reason.trim();
                found = true;
                break;
            }
        }
        if (!found) {
            WatchEntry entry = new WatchEntry();
            entry.modId = normalizedId;
            entry.severity = "WARN";
            entry.reason = reason == null ? "" : reason.trim();
            ENTRIES.add(entry);
        }

        save();
        scanLoadedMods();
    }

    public static synchronized void removeFromBlacklist(String modId) {
        ENTRIES.removeIf(entry -> entry.modId.equals(modId));
        save();
        scanLoadedMods();
    }

    public static synchronized boolean isBlacklisted(String modId) {
        return ENTRIES.stream().anyMatch(entry -> entry.modId.equals(modId));
    }

    public static synchronized List<Match> getMatches() {
        return List.copyOf(MATCHES);
    }

    public static synchronized List<WatchEntry> getEntries() {
        return List.copyOf(ENTRIES);
    }

    private static void save() {
        try {
            Files.createDirectories(watchlistPath().getParent());
            Files.writeString(watchlistPath(), GSON.toJson(ENTRIES), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            Dontallowthat.LOGGER.error("Could not save ModWatch watchlist {}", watchlistPath(), exception);
        }
    }

    private static boolean versionMatches(WatchEntry entry, ArtifactVersion loadedVersion) {
        if (entry.version != null && !entry.version.isBlank()) {
            return entry.version.trim().equals(loadedVersion.toString());
        }
        if (entry.versionRange == null || entry.versionRange.isBlank()) {
            return true;
        }

        try {
            VersionRange range = VersionRange.createFromVersionSpec(entry.versionRange.trim());
            return range.containsVersion(loadedVersion);
        } catch (InvalidVersionSpecificationException exception) {
            Dontallowthat.LOGGER.warn(
                    "Ignoring invalid ModWatch versionRange '{}' for mod '{}'",
                    entry.versionRange,
                    entry.modId,
                    exception);
            return false;
        }
    }

    private static String normalizeSeverity(String severity) {
        if (severity == null) {
            return "WARN";
        }
        return switch (severity.trim().toUpperCase()) {
            case "INFO" -> "INFO";
            case "ERROR" -> "ERROR";
            default -> "WARN";
        };
    }

    public static final class WatchEntry {
        public String modId;
        public String version;
        public String versionRange;
        public String severity;
        public String reason;
    }

    public record Match(String modId, String displayName, String version, String severity, String reason) {
    }
}
