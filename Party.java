package com.resourcecontracts.common.contract;

import net.minecraft.nbt.NBTTagCompound;

import java.util.UUID;

/** Customer or contractor of a contract. */
public class Party {
    public String name = "";
    public UUID uuid;
    /** Signature time in epoch millis, 0 = not signed. */
    public long signedAt;

    public boolean isSet() {
        return uuid != null;
    }

    public boolean isSigned() {
        return signedAt > 0;
    }

    public boolean is(UUID other) {
        return uuid != null && uuid.equals(other);
    }

    public void clear() {
        name = "";
        uuid = null;
        signedAt = 0;
    }

    public NBTTagCompound write() {
        NBTTagCompound t = new NBTTagCompound();
        t.setString("Name", name);
        if (uuid != null) {
            t.setUniqueId("Uuid", uuid);
        }
        t.setLong("Signed", signedAt);
        return t;
    }

    public static Party read(NBTTagCompound t) {
        Party p = new Party();
        p.name = t.getString("Name");
        if (t.hasUniqueId("Uuid")) {
            p.uuid = t.getUniqueId("Uuid");
        }
        p.signedAt = t.getLong("Signed");
        return p;
    }
}
