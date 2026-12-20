package com.resourcecontracts.util;

import com.resourcecontracts.common.resource.CountMode;
import com.resourcecontracts.common.resource.NbtRule;
import com.resourcecontracts.common.resource.ResourceDef;
import com.resourcecontracts.common.resource.ResourceType;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.oredict.OreDictionary;

/**
 * Decides whether an item stack / block satisfies a {@link ResourceDef} and how many "units" it is worth.
 * Used exclusively on the server for validation.
 */
public final class ResourceMatcher {
    private ResourceMatcher() {
    }

    // ------------------------------------------------------------------ identity

    private static boolean oreDictMatches(String oreName, ItemStack stack) {
        if (oreName == null || stack.isEmpty() || !OreDictionary.doesOreNameExist(oreName)) {
            return false;
        }
        for (int id : OreDictionary.getOreIDs(stack)) {
            if (oreName.equals(OreDictionary.getOreName(id))) {
                return true;
            }
        }
        return false;
    }

    public static boolean matchesIdentity(ResourceDef d, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (d.registryName != null) {
            ResourceLocation rl = stack.getItem().getRegistryName();
            if (rl != null && rl.toString().equalsIgnoreCase(d.registryName)
                    && (d.meta < 0 || stack.getMetadata() == d.meta)) {
                return true;
            }
        }
        return oreDictMatches(d.oreDict, stack);
    }

    /** Matches a mined block (used for optional auto tracking of BLOCK resources). */
    public static boolean matchesBlock(ResourceDef d, IBlockState state) {
        if (d.type != ResourceType.BLOCK) {
            return false;
        }
        Block block = state.getBlock();
        int meta = block.getMetaFromState(state);
        if (d.registryName != null) {
            ResourceLocation rl = block.getRegistryName();
            if (rl != null && rl.toString().equalsIgnoreCase(d.registryName) && (d.meta < 0 || meta == d.meta)) {
                return true;
            }
        }
        if (d.oreDict != null) {
            Item item = Item.getItemFromBlock(block);
            if (item != null && item != net.minecraft.init.Items.AIR) {
                return oreDictMatches(d.oreDict, new ItemStack(item, 1, meta));
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ units

    /**
     * How many resource units ONE item of this stack is worth for the given definition
     * (0 = the stack does not satisfy the definition).
     * BLOCK / ITEM: always 1. BARREL: depends on countMode / requireFull / NBT contents.
     */
    public static long unitsPerItem(ResourceDef d, ItemStack stack) {
        if (stack.isEmpty() || !d.enabled || !matchesIdentity(d, stack)) {
            return 0;
        }
        NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
        for (NbtRule rule : d.nbtMatch) {
            if (!rule.test(tag)) {
                return 0;
            }
        }
        if (d.type != ResourceType.BARREL) {
            return 1;
        }

        FluidInfo info = readFluid(d, stack, tag);
        if (d.fluidName != null && (info.fluid == null || !info.fluid.equalsIgnoreCase(d.fluidName))) {
            return 0;
        }
        boolean full = info.amount >= 0 && info.capacity > 0 && info.amount >= info.capacity;

        if (d.requireFull) {
            if (!full) {
                return 0;
            }
            return d.countMode == CountMode.ITEMS ? 1 : info.amount;
        }
        if (d.countMode == CountMode.ITEMS) {
            return 1;
        }
        return Math.max(0, info.amount);
    }

    private static final class FluidInfo {
        long amount = -1;
        long capacity = -1;
        String fluid;
    }

    private static FluidInfo readFluid(ResourceDef d, ItemStack stack, NBTTagCompound tag) {
        FluidInfo info = new FluidInfo();

        if (d.amountTag != null) {
            Long a = NbtUtil.asLong(NbtUtil.getByPath(tag, d.amountTag));
            if (a != null) {
                info.amount = a;
            }
        }
        if (d.fluidTag != null) {
            info.fluid = NbtUtil.asString(NbtUtil.getByPath(tag, d.fluidTag));
        }
        if (d.capacity > 0) {
            info.capacity = d.capacity;
        } else if (d.capacityTag != null) {
            Long c = NbtUtil.asLong(NbtUtil.getByPath(tag, d.capacityTag));
            if (c != null) {
                info.capacity = c;
            }
        }

        boolean needCapability = info.amount < 0 || info.capacity <= 0 || (d.fluidName != null && info.fluid == null);
        if (needCapability) {
            ItemStack one = stack.copy();
            one.setCount(1);
            IFluidHandlerItem handler = FluidUtil.getFluidHandler(one);
            if (handler != null) {
                IFluidTankProperties[] tanks = handler.getTankProperties();
                if (tanks != null && tanks.length > 0) {
                    IFluidTankProperties t = tanks[0];
                    FluidStack fs = t.getContents();
                    if (info.amount < 0) {
                        info.amount = fs == null ? 0 : fs.amount;
                    }
                    if (info.capacity <= 0) {
                        info.capacity = t.getCapacity();
                    }
                    if (info.fluid == null && fs != null && fs.getFluid() != null) {
                        info.fluid = fs.getFluid().getName();
                    }
                }
            }
        }
        return info;
    }

    /** Debug helper used by /contracts inspect. */
    public static String describe(ResourceDef d) {
        StringBuilder sb = new StringBuilder(d.type.name().toLowerCase());
        if (d.registryName != null) {
            sb.append(' ').append(d.registryName);
        }
        if (d.oreDict != null) {
            sb.append(" [").append(d.oreDict).append(']');
        }
        return sb.toString();
    }

    /** Raw NBT access for callers that need it. */
    public static NBTBase nbt(ItemStack stack, String path) {
        return stack.hasTagCompound() ? NbtUtil.getByPath(stack.getTagCompound(), path) : null;
    }
}
