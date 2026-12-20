package com.resourcecontracts.registry;

import com.resourcecontracts.common.item.ItemContract;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.items.ItemStackHandler;

/** The contract terminal: holds one contract item; the GUI delivers resources against that contract. */
public class TileContractDesk extends TileEntity {
    public final ItemStackHandler contractSlot = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ItemContract;
        }

        @Override
        protected void onContentsChanged(int slot) {
            markDirty();
        }
    };

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);
        nbt.setTag("Contract", contractSlot.serializeNBT());
        return nbt;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        contractSlot.deserializeNBT(nbt.getCompoundTag("Contract"));
    }
}
