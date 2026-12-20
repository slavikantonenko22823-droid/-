package com.resourcecontracts.common.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.resourcecontracts.ResourceContracts;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads {@code config/resourcecontracts/resources.json}. The parsed map is swapped atomically, so
 * {@code /contracts reload} is safe at any time; on a parse error the previous config is kept.
 */
public final class ResourceConfig {
    private static final String DEFAULT_RESOURCE = "/assets/resourcecontracts/default_resources.json";

    private static volatile Map<String, ResourceDef> defs = Collections.emptyMap();
    private static File file;

    private ResourceConfig() {
    }

    public static void init(File configFile) {
        file = configFile;
        String error = reload();
        if (error != null) {
            ResourceContracts.LOGGER.error("resources.json could not be loaded: {}", error);
        }
    }

    /** @return null on success, otherwise a human readable error (the old config stays active). */
    public static synchronized String reload() {
        try {
            if (!file.exists()) {
                writeDefaults();
            }
            JsonElement root;
            try (Reader r = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                root = new JsonParser().parse(r);
            }
            Map<String, ResourceDef> parsed = parse(root);
            defs = Collections.unmodifiableMap(parsed);
            ResourceContracts.LOGGER.info("Loaded {} contract resources", parsed.size());
            return null;
        } catch (Exception e) {
            return e.getClass().getSimpleName() + ": " + e.getMessage();
        }
    }

    private static void writeDefaults() throws IOException {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try (InputStream in = ResourceConfig.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (in == null) {
                throw new IOException("default_resources.json is missing from the mod jar");
            }
            Files.copy(in, file.toPath());
        }
    }

    private static Map<String, ResourceDef> parse(JsonElement root) {
        JsonArray array;
        if (root.isJsonArray()) {
            array = root.getAsJsonArray();
        } else if (root.isJsonObject() && root.getAsJsonObject().has("resources")) {
            array = root.getAsJsonObject().getAsJsonArray("resources");
        } else {
            throw new IllegalArgumentException("expected an object with a \"resources\" array");
        }
        Map<String, ResourceDef> out = new LinkedHashMap<>();
        int i = 0;
        for (JsonElement e : array) {
            i++;
            if (!e.isJsonObject()) {
                throw new IllegalArgumentException("resources[" + (i - 1) + "] is not an object");
            }
            ResourceDef d;
            try {
                d = parseDef(e.getAsJsonObject());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("resources[" + (i - 1) + "]: " + ex.getMessage());
            }
            if (out.containsKey(d.key)) {
                throw new IllegalArgumentException("duplicate key '" + d.key + "'");
            }
            out.put(d.key, d);
        }
        return out;
    }

    private static ResourceDef parseDef(JsonObject o) {
        ResourceDef d = new ResourceDef();
        d.key = str(o, "key", null);
        if (d.key == null || !d.key.matches("[a-z0-9_]{1,40}")) {
            throw new IllegalArgumentException("invalid key '" + d.key + "' (use a-z, 0-9, _)");
        }
        d.type = ResourceType.parse(str(o, "type", "item"));
        d.registryName = blankToNull(str(o, "registryName", null));
        d.oreDict = blankToNull(str(o, "oreDict", null));
        if (d.registryName == null && d.oreDict == null) {
            throw new IllegalArgumentException("'" + d.key + "' needs registryName and/or oreDict");
        }
        d.meta = (int) num(o, "meta", -1);
        d.displayName = str(o, "displayName", d.key);
        d.icon = blankToNull(str(o, "icon", d.registryName));
        d.enabled = bool(o, "enabled", true);

        if (o.has("nbtMatch") && !o.get("nbtMatch").isJsonNull()) {
            JsonElement m = o.get("nbtMatch");
            if (m.isJsonArray()) {
                for (JsonElement r : m.getAsJsonArray()) {
                    if (!r.isJsonObject()) {
                        throw new IllegalArgumentException("nbtMatch entries must be objects");
                    }
                    JsonObject ro = r.getAsJsonObject();
                    String path = str(ro, "path", null);
                    if (path == null || path.isEmpty()) {
                        throw new IllegalArgumentException("nbtMatch entry without path");
                    }
                    d.nbtMatch.add(new NbtRule(path, str(ro, "value", ""), NbtRule.Op.parse(str(ro, "op", "eq"))));
                }
            } else if (m.isJsonObject()) {
                for (Map.Entry<String, JsonElement> en : m.getAsJsonObject().entrySet()) {
                    d.nbtMatch.add(new NbtRule(en.getKey(), en.getValue().getAsString(), NbtRule.Op.EQ));
                }
            } else {
                throw new IllegalArgumentException("nbtMatch must be an array or an object");
            }
        }

        d.requireFull = bool(o, "requireFull", false);
        d.countMode = CountMode.parse(str(o, "countMode", "items"));
        d.amountTag = blankToNull(str(o, "amountTag", null));
        d.fluidTag = blankToNull(str(o, "fluidTag", null));
        d.fluidName = blankToNull(str(o, "fluidName", null));
        d.capacityTag = blankToNull(str(o, "capacityTag", null));
        d.capacity = (long) num(o, "capacity", 0);
        return d;
    }

    private static String str(JsonObject o, String k, String def) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? def : e.getAsString();
    }

    private static double num(JsonObject o, String k, double def) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? def : e.getAsDouble();
    }

    private static boolean bool(JsonObject o, String k, boolean def) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? def : e.getAsBoolean();
    }

    private static String blankToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }

    // ------------------------------------------------------------------ access

    public static ResourceDef get(String key) {
        return key == null ? null : defs.get(key);
    }

    public static List<ResourceDef> enabled() {
        List<ResourceDef> out = new ArrayList<>();
        for (ResourceDef d : defs.values()) {
            if (d.enabled) {
                out.add(d);
            }
        }
        return out;
    }

    public static int size() {
        return defs.size();
    }
}
