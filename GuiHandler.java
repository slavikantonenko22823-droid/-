package com.resourcecontracts.gui;

import com.resourcecontracts.common.item.ItemContract;
import com.resourcecontracts.registry.TileContractDesk;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

import java.util.UUID;

public class GuiHandler implements IGuiHandler {
    public static final int GUI_ITEM_MAIN = 0;
    public static final int GUI_ITEM_OFF = 1;
    public static final int GUI_DESK = 2;

    private ContainerContract container(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == GUI_ITEM_MAIN || id == GUI_ITEM_OFF) {
            ItemStack stack = player.getHeldItem(id == GUI_ITEM_MAIN ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND);
            UUID cid = ItemContract.getId(stack);
            return cid == null ? null : new ContainerContract(player, cid);
        }
        if (id == GUI_DESK) {
            TileEntity te = world.getTileEntity(new BlockPos(x, y, z));
            if (te instanceof TileContractDesk) {
                return new ContainerContract(player, (TileContractDesk) te);
            }
        }
        return null;
    }

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return container(id, player, world, x, y, z);
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        ContainerContract c = container(id, player, world, x, y, z);
        return c == null ? null : new GuiContractScreen(c);
    }
}
