package com.resourcecontracts.registry;

import com.resourcecontracts.common.item.ItemContract;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;

public final class ModItems {
    public static final ItemContract CONTRACT = new ItemContract();
    public static final Item CONTRACT_DESK_ITEM = createDeskItem();

    private ModItems() {
    }

    private static Item createDeskItem() {
        ItemBlock ib = new ItemBlock(ModBlocks.CONTRACT_DESK);
        ib.setRegistryName(ModBlocks.CONTRACT_DESK.getRegistryName());
        return ib;
    }
}
