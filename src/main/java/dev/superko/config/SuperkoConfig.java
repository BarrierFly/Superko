package dev.superko.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.superko.SuperkoLogger;
import dev.superko.SuperkoMod;
import dev.superko.compat.RegistryCompat;
import dev.superko.core.SuperkoJudge;
import dev.superko.core.SuperkoLog;
import net.fabricmc.loader.api.FabricLoader;
//? if >=1.21.11 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.world.level.block.Block;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Standalone config stored at {@code config/superko.json}. Defaults: enabled, console-only
 * logging, no exempt blocks (Q5).
 */
public final class SuperkoConfig {
    public boolean enabled = true;
    public String logLevel = "console";
    public List<String> exemptBlocks = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static SuperkoConfig instance = new SuperkoConfig();
    private static volatile Set<String> exempt = Collections.emptySet();

    private SuperkoConfig() {
    }

    public static SuperkoConfig get() {
        return instance;
    }

    public static synchronized void load() {
        Path path = configPath();
        try {
            if (Files.exists(path)) {
                SuperkoConfig read = GSON.fromJson(
                        new String(Files.readAllBytes(path), StandardCharsets.UTF_8), SuperkoConfig.class);
                instance = read != null ? read : new SuperkoConfig();
                instance.normalize();
            } else {
                instance = new SuperkoConfig();
                save();
            }
        } catch (Exception e) {
            SuperkoLogger.LOGGER.error("[Superko] Failed to read superko.json, using defaults", e);
            instance = new SuperkoConfig();
        }
        apply();
    }

    /**
     * Gson only fills the fields present in the JSON; an explicit {@code null} lands in the
     * field as null. {@link #apply()} would then build the exempt set from invalid entries,
     * and an exception escaping there would bypass load()'s defaults-on-error catch and
     * abort mod init — so sanitize the deserialized instance before anything reads it.
     */
    private void normalize() {
        if (logLevel == null) {
            logLevel = "console";
        }
        if (exemptBlocks == null) {
            exemptBlocks = new ArrayList<>();
        } else {
            exemptBlocks.removeIf(Objects::isNull);
        }
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(configPath().getParent());
            Files.write(configPath(), GSON.toJson(instance).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            SuperkoLogger.LOGGER.error("[Superko] Failed to write superko.json", e);
        }
    }

    public static void apply() {
        SuperkoJudge.enabled = instance.enabled;
        SuperkoLog.configure(parseLogLevel(instance.logLevel), SuperkoMod.LOG_SINK);
        exempt = Collections.unmodifiableSet(new HashSet<>(instance.exemptBlocks));
    }

    private static int parseLogLevel(String s) {
        switch (s == null ? "" : s.toLowerCase(Locale.ROOT)) {
            case "none":
                return SuperkoLog.LEVEL_NONE;
            case "broadcast":
                return SuperkoLog.LEVEL_BROADCAST;
            case "debug":
                return SuperkoLog.LEVEL_DEBUG;
            default:
                return SuperkoLog.LEVEL_CONSOLE;
        }
    }

    public static void setEnabled(boolean on) {
        instance.enabled = on;
        apply();
        save();
    }

    public static void setLogLevel(String level) {
        instance.logLevel = level.toLowerCase(Locale.ROOT);
        apply();
        save();
    }

    public static boolean isExempt(Block block) {
        return exempt.contains(RegistryCompat.keyOf(block).toString());
    }

    /** Adds a block id ("minecraft:piston" or "piston"); false if unknown or already present. */
    public static boolean addExempt(String id) {
        //? if >=1.21.11 {
        /*Identifier rl = parseBlockId(id);
        *///?} else {
        ResourceLocation rl = parseBlockId(id);
        //?}
        if (rl == null || !RegistryCompat.containsBlock(rl)) {
            return false;
        }
        String key = rl.toString();
        if (instance.exemptBlocks.contains(key)) {
            return false;
        }
        instance.exemptBlocks.add(key);
        apply();
        save();
        return true;
    }

    /** Removes a block id; false if it was not on the list. */
    public static boolean removeExempt(String id) {
        //? if >=1.21.11 {
        /*Identifier rl = parseBlockId(id);
        *///?} else {
        ResourceLocation rl = parseBlockId(id);
        //?}
        if (rl == null) {
            return false;
        }
        String key = rl.toString();
        if (!instance.exemptBlocks.remove(key)) {
            return false;
        }
        apply();
        save();
        return true;
    }

    public static List<String> exemptList() {
        return Collections.unmodifiableList(new ArrayList<>(instance.exemptBlocks));
    }

    //? if >=1.21.11 {
    /*public static Identifier parseBlockId(String id) {
    *///?} else {
    public static ResourceLocation parseBlockId(String id) {
    //?}
        String withNs = id.indexOf(':') >= 0 ? id : "minecraft:" + id;
        //? if >=1.21.11 {
        /*return Identifier.tryParse(withNs);
        *///?} else {
        return ResourceLocation.tryParse(withNs);
        //?}
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("superko.json");
    }
}
