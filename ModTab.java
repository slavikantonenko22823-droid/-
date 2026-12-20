package com.resourcecontracts.registry;

import com.resourcecontracts.Reference;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;

public final class ModTab {
    public static final CreativeTabs TAB = new CreativeTabs(Reference.MODID) {
        @Override
        public ItemStack getTabIconItem() {
            return new ItemStack(ModItems.CONTRACT);
        }
    };

    private ModTab() {
    }
}
