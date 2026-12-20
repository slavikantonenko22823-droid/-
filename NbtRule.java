package com.resourcecontracts.common.resource;

import com.resourcecontracts.util.NbtUtil;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;

/** One NBT condition from {@code nbtMatch} in resources.json. */
public class NbtRule {
    public enum Op {
        EQ, NE, GT, GTE, LT, LTE, EXISTS, ABSENT;

        public static Op parse(String s) {
            if (s == null || s.trim().isEmpty()) {
                return EQ;
            }
            String t = s.trim().toLowerCase();
            switch (t) {
                case "eq":
                case "=":
                case "==":
                    return EQ;
                case "ne":
                case "!=":
                    return NE;
                case "gt":
                case ">":
                    return GT;
                case "gte":
                case ">=":
                    return GTE;
                case "lt":
                case "<":
                    return LT;
                case "lte":
                case "<=":
                    return LTE;
                case "exists":
                    return EXISTS;
                case "absent":
                    return ABSENT;
                default:
                    throw new IllegalArgumentException("unknown nbt op '" + s + "'");
            }
        }
    }

    public final String path;
    public final String value;
    public final Op op;

    public NbtRule(String path, String value, Op op) {
        this.path = path;
        this.value = value == null ? "" : value;
        this.op = op;
    }

    public boolean test(NBTTagCompound root) {
        NBTBase tag = NbtUtil.getByPath(root, path);
        if (op == Op.EXISTS) {
            return tag != null;
        }
        if (op == Op.ABSENT) {
            return tag == null;
        }
        if (tag == null) {
            return false;
        }
        if (op == Op.EQ || op == Op.NE) {
            boolean equal;
            Double a = NbtUtil.asDouble(tag);
            Double b = NbtUtil.parseDouble(value);
            if (a != null && b != null) {
                equal = a.doubleValue() == b.doubleValue();
            } else {
                String s = NbtUtil.asString(tag);
                equal = s != null && s.equalsIgnoreCase(value);
            }
            return op == Op.EQ ? equal : !equal;
        }
        Double a = NbtUtil.asDouble(tag);
        Double b = NbtUtil.parseDouble(value);
        if (a == null || b == null) {
            return false;
        }
        switch (op) {
            case GT:
                return a > b;
            case GTE:
                return a >= b;
            case LT:
                return a < b;
            case LTE:
                return a <= b;
            default:
                return false;
        }
    }
}
