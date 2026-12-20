package com.resourcecontracts.client;

import com.resourcecontracts.common.resource.ClientResources;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ClientUtil {
    private ClientUtil() {
    }

    /** Translates a lang key or returns the text unchanged when it is not a key (custom names in resources.json). */
    public static String tr(String keyOrText, Object... args) {
        if (keyOrText == null) {
            return "";
        }
        return I18n.hasKey(keyOrText) ? I18n.format(keyOrText, args) : keyOrText;
    }

    public static String resourceName(String key) {
        ClientResources.Info info = ClientResources.get(key);
        return info == null ? key : tr(info.displayName);
    }

    public static String duration(long millis) {
        long minutes = Math.max(0, millis / 60000L);
        long d = minutes / 1440;
        long h = (minutes % 1440) / 60;
        long m = minutes % 60;
        if (d > 0) {
            return d + "d " + h + "h";
        }
        if (h > 0) {
            return h + "h " + m + "m";
        }
        return m + "m";
    }
}
