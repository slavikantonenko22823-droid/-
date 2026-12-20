package com.resourcecontracts.util;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTPrimitive;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import java.util.ArrayList;
import java.util.List;

/** NBT helpers: dotted-path lookup, value conversion and (de)serialisation of item lists. */
public final class NbtUtil {
    private NbtUtil() {
    }

    /**
     * Looks up a value by a dotted path, e.g. {@code Fluid.Amount} or {@code Tanks[0].Amount}.
     * Returns null when any segment is missing.
     */
    public static NBTBase getByPath(NBTTagCompound root, String path) {
        if (root == null || path == null || path.isEmpty()) {
            return null;
        }
        NBTBase cur = root;
        for (String part : path.split("\\.")) {
            if (!(cur instanceof NBTTagCompound)) {
                return null;
            }
            String name = part;
            int index = -1;
            int bracket = part.indexOf('[');
            if (bracket > 0 && part.endsWith("]")) {
                try {
                    index = Integer.parseInt(part.substring(bracket + 1, part.length() - 1));
                } catch (NumberFormatException e) {
                    return null;
                }
                name = part.substring(0, bracket);
            }
            NBTTagCompound compound = (NBTTagCompound) cur;
            if (!compound.hasKey(name)) {
                return null;
            }
            cur = compound.getTag(name);
            if (index >= 0) {
                if (!(cur instanceof NBTTagList)) {
                    return null;
                }
                NBTTagList list = (NBTTagList) cur;
                if (index >= list.tagCount()) {
                    return null;
                }
                cur = list.get(index);
            }
        }
        return cur;
    }

    public static Double asDouble(NBTBase tag) {
        if (tag instanceof NBTPrimitive) {
            return ((NBTPrimitive) tag).getDouble();
        }
        if (tag instanceof NBTTagString) {
            return parseDouble(((NBTTagString) tag).getString());
        }
        return null;
    }

    public static Long asLong(NBTBase tag) {
        if (tag instanceof NBTPrimitive) {
            return ((NBTPrimitive) tag).getLong();
        }
        if (tag instanceof NBTTagString) {
            Double d = parseDouble(((NBTTagString) tag).getString());
            return d == null ? null : (long) d.doubleValue();
        }
        return null;
    }

    public static String asString(NBTBase tag) {
        if (tag == null) {
            return null;
        }
        if (tag instanceof NBTTagString) {
            return ((NBTTagString) tag).getString();
        }
        if (tag instanceof NBTPrimitive) {
            NBTPrimitive p = (NBTPrimitive) tag;
            double d = p.getDouble();
            if (d == Math.rint(d) && Math.abs(d) < 9.0E15) {
                return Long.toString(p.getLong());
            }
            return Double.toString(d);
        }
        return tag.toString();
    }

    public static Double parseDouble(String s) {
        if (s == null) {
            return null;
        }
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Serialises item stacks (each stack count must be &lt;= 127, i.e. a normal stack). */
    public static NBTTagList writeStacks(List<net.minecraft.item.ItemStack> stacks) {
        NBTTagList list = new NBTTagList();
        for (ItemStack s : stacks) {
            if (!s.isEmpty()) {
                list.appendTag(s.writeToNBT(new NBTTagCompound()));
            }
        }
        return list;
    }

    public static List<ItemStack> readStacks(NBTTagList list) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < list.tagCount(); i++) {
            ItemStack s = new ItemStack(list.getCompoundTagAt(i));
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    public static int totalCount(List<ItemStack> stacks) {
        int n = 0;
        for (ItemStack s : stacks) {
            n += s.getCount();
        }
        return n;
    }
}
