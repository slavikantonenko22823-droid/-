package com.resourcecontracts.common.resource;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight, client-side view of the server's resource list (key / type / name / icon),
 * synchronised by {@code PacketSyncResources}. Kept separate from {@link ResourceConfig}
 * so that a single-player client never overwrites the integrated server's real rules.
 */
public final class ClientResources {
    public static final class Info {
        public final String key;
        public final ResourceType type;
        public final String displayName;
        public final String icon;

        public Info(String key, ResourceType type, String displayName, String icon) {
            this.key = key;
            this.type = type;
            this.displayName = displayName;
            this.icon = icon;
        }
    }

    private static volatile List<Info> list = Collections.emptyList();
    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private ClientResources() {
    }

    public static void set(List<Info> infos) {
        list = Collections.unmodifiableList(new ArrayList<>(infos));
        ICONS.clear();
    }

    public static List<Info> all() {
        return list;
    }

    public static Info get(String key) {
        for (Info i : list) {
            if (i.key.equals(key)) {
                return i;
            }
        }
        return null;
    }

    /** The key following {@code key} in the list (wraps around); the first key if {@code key} is unknown. */
    public static String next(String key) {
        List<Info> l = list;
        if (l.isEmpty()) {
            return key;
        }
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).key.equals(key)) {
                return l.get((i + 1) % l.size()).key;
            }
        }
        return l.get(0).key;
    }

    public static ItemStack icon(String key) {
        ItemStack cached = ICONS.get(key);
        if (cached != null) {
            return cached;
        }
        ItemStack result = ItemStack.EMPTY;
        Info info = get(key);
        if (info != null && info.icon != null) {
            String name = info.icon;
            int meta = 0;
            int at = name.indexOf('@');
            if (at > 0) {
                try {
                    meta = Integer.parseInt(name.substring(at + 1));
                } catch (NumberFormatException ignored) {
                }
                name = name.substring(0, at);
            }
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(name));
            if (item != null && item != net.minecraft.init.Items.AIR) {
                result = new ItemStack(item, 1, meta);
            }
        }
        ICONS.put(key, result);
        return result;
    }
}
