package com.resourcecontracts.gui;

import com.resourcecontracts.common.contract.Contract;
import com.resourcecontracts.common.contract.ContractManager;
import com.resourcecontracts.common.contract.ContractService;
import com.resourcecontracts.common.item.ItemContract;
import com.resourcecontracts.network.PacketHandler;
import com.resourcecontracts.network.PacketSyncContract;
import com.resourcecontracts.registry.TileContractDesk;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Container for the contract screen (held item or desk). Slots 0-8 are a temporary 3x3 delivery buffer: its
 * contents are only moved into a contract by {@link ContractService} (server side) and are returned to the
 * player when the screen closes, so nothing can be lost or duplicated by closing / disconnecting.
 */
public class ContainerContract extends Container {
    public static final int DELIVERY_X = 185;
    public static final int DELIVERY_Y = 166;
    public static final int INV_X = 8;
    public static final int INV_Y = 166;
    public static final int HOTBAR_Y = 224;
    public static final int DESK_SLOT_X = 234;
    public static final int DESK_SLOT_Y = 3;

    private static final int DELIVERY_SLOTS = 9;
    private static final int PLAYER_END = 45;
    private static final int DESK_INDEX = 45;

    private final EntityPlayer player;
    @Nullable
    private final TileContractDesk desk;
    @Nullable
    private final UUID fixedId;
    private final ItemStackHandler delivery = new ItemStackHandler(DELIVERY_SLOTS);

    /** Client only: the edit panel hides all slots. */
    public boolean editMode;

    private UUID lastId;
    private int lastVersion = -1;

    public ContainerContract(EntityPlayer player, UUID id) {
        this(player, id, null);
    }

    public ContainerContract(EntityPlayer player, TileContractDesk desk) {
        this(player, null, desk);
    }

    private ContainerContract(EntityPlayer player, @Nullable UUID id, @Nullable TileContractDesk desk) {
        this.player = player;
        this.fixedId = id;
        this.desk = desk;

        for (int i = 0; i < DELIVERY_SLOTS; i++) {
            addSlotToContainer(new HandlerSlot(delivery, i, DELIVERY_X + (i % 3) * 18, DELIVERY_Y + (i / 3) * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlotToContainer(new InvSlot(player.inventory, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlotToContainer(new InvSlot(player.inventory, col, INV_X + col * 18, HOTBAR_Y));
        }
        if (desk != null) {
            addSlotToContainer(new HandlerSlot(desk.contractSlot, 0, DESK_SLOT_X, DESK_SLOT_Y));
        }
    }

    // ------------------------------------------------------------------ accessors used by ContractService / GUI

    public boolean hasDesk() {
        return desk != null;
    }

    @Nullable
    public UUID getContractId() {
        if (desk != null) {
            return ItemContract.getId(desk.contractSlot.getStackInSlot(0));
        }
        return fixedId;
    }

    public IItemHandler getDeliveryHandler() {
        return delivery;
    }

    public int firstDeliverySlot() {
        return 0;
    }

    public int lastDeliverySlot() {
        return DELIVERY_SLOTS - 1;
    }

    // ------------------------------------------------------------------ Container

    @Override
    public boolean canInteractWith(EntityPlayer p) {
        if (desk != null) {
            return desk.getWorld() != null && desk.getWorld().getTileEntity(desk.getPos()) == desk
                    && p.getDistanceSq(desk.getPos().getX() + 0.5, desk.getPos().getY() + 0.5,
                    desk.getPos().getZ() + 0.5) <= 64.0;
        }
        return true;
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (player.world.isRemote || !(player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP p = (EntityPlayerMP) player;
        UUID id = getContractId();
        if (id == null || p.getServer() == null) {
            lastId = null;
            lastVersion = -1;
            return;
        }
        Contract c = ContractManager.get(p.getServer()).get(id);
        if (c == null || !ContractService.canView(p, c)) {
            return;
        }
        if (!id.equals(lastId) || c.version != lastVersion) {
            lastId = id;
            lastVersion = c.version;
            PacketHandler.sendTo(new PacketSyncContract(c), p);
        }
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer p, int index) {
        Slot slot = inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getStack();
        ItemStack copy = stack.copy();
        if (index < DELIVERY_SLOTS || index == DESK_INDEX) {
            if (!mergeItemStack(stack, DELIVERY_SLOTS, PLAYER_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            if (desk != null && stack.getItem() instanceof ItemContract) {
                moved = mergeItemStack(stack, DESK_INDEX, DESK_INDEX + 1, false);
            }
            if (!moved && !mergeItemStack(stack, 0, DELIVERY_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.putStack(ItemStack.EMPTY);
        } else {
            slot.onSlotChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(p, stack);
        return copy;
    }

    @Override
    public void onContainerClosed(EntityPlayer p) {
        super.onContainerClosed(p);
        if (!p.world.isRemote) {
            for (int i = 0; i < DELIVERY_SLOTS; i++) {
                ItemStack st = delivery.getStackInSlot(i);
                if (!st.isEmpty()) {
                    delivery.setStackInSlot(i, ItemStack.EMPTY);
                    ItemHandlerHelper.giveItemToPlayer(p, st);
                }
            }
        }
    }

    // ------------------------------------------------------------------ slots hidden in edit mode

    private class HandlerSlot extends SlotItemHandler {
        HandlerSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public boolean isEnabled() {
            return !editMode;
        }
    }

    private class InvSlot extends Slot {
        InvSlot(net.minecraft.inventory.IInventory inv, int index, int x, int y) {
            super(inv, index, x, y);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public boolean isEnabled() {
            return !editMode;
        }
    }
}
