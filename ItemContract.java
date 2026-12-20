package com.resourcecontracts.common.item;

import com.resourcecontracts.Reference;
import com.resourcecontracts.ResourceContracts;
import com.resourcecontracts.client.ClientTooltip;
import com.resourcecontracts.common.ContractsConfig;
import com.resourcecontracts.common.contract.Contract;
import com.resourcecontracts.common.contract.ClientContracts;
import com.resourcecontracts.common.contract.ContractManager;
import com.resourcecontracts.common.contract.ContractService;
import com.resourcecontracts.gui.GuiHandler;
import com.resourcecontracts.registry.ModTab;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * The contract paper. The stack only stores a reference (the contract UUID); all real data lives in
 * {@link ContractManager}, so copying or hand-editing the item gives nothing.
 */
public class ItemContract extends Item {
    public static final String TAG = "ContractId";

    public ItemContract() {
        setRegistryName(Reference.MODID, "contract");
        setUnlocalizedName("contract");
        setCreativeTab(ModTab.TAB);
        setMaxStackSize(1);
    }

    @Nullable
    public static UUID getId(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemContract)) {
            return null;
        }
        NBTTagCompound t = stack.getTagCompound();
        return t != null && t.hasUniqueId(TAG) ? t.getUniqueId(TAG) : null;
    }

    public static ItemStack bound(UUID id) {
        ItemStack s = new ItemStack(com.resourcecontracts.registry.ModItems.CONTRACT);
        NBTTagCompound t = new NBTTagCompound();
        t.setUniqueId(TAG, id);
        s.setTagCompound(t);
        return s;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        if (!(player instanceof EntityPlayerMP)) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        EntityPlayerMP p = (EntityPlayerMP) player;
        ContractManager manager = ContractManager.get(p.getServer());
        UUID id = getId(stack);

        if (id == null) {
            // A blank paper: create a new DRAFT in the registry and bind this item to it.
            if (manager.countOpenCreatedBy(p.getUniqueID()) >= ContractsConfig.maxOpenContractsPerPlayer) {
                p.sendStatusMessage(new TextComponentTranslation("msg.resourcecontracts.limit",
                        ContractsConfig.maxOpenContractsPerPlayer).setStyle(
                        new net.minecraft.util.text.Style().setColor(TextFormatting.RED)), true);
                return new ActionResult<>(EnumActionResult.FAIL, stack);
            }
            Contract c = manager.create(p);
            ContractService.changed(p.getServer(), c);
            ItemStack bound = bound(c.id);
            if (stack.getCount() > 1) {
                stack.shrink(1);
                ItemHandlerHelper.giveItemToPlayer(p, bound);
                p.sendStatusMessage(new TextComponentTranslation("msg.resourcecontracts.created_split"), true);
                return new ActionResult<>(EnumActionResult.SUCCESS, stack);
            }
            player.setHeldItem(hand, bound);
            stack = bound;
            id = c.id;
        } else if (manager.get(id) == null) {
            p.sendStatusMessage(new TextComponentTranslation("msg.resourcecontracts.not_found"), true);
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        } else {
            Contract c = manager.get(id);
            if (!ContractService.canView(p, c)) {
                p.sendStatusMessage(new TextComponentTranslation("msg.resourcecontracts.no_access"), true);
                return new ActionResult<>(EnumActionResult.FAIL, stack);
            }
        }

        int gui = hand == EnumHand.MAIN_HAND ? GuiHandler.GUI_ITEM_MAIN : GuiHandler.GUI_ITEM_OFF;
        player.openGui(ResourceContracts.instance, gui, world, 0, 0, 0);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        String base = super.getItemStackDisplayName(stack);
        UUID id = getId(stack);
        if (id != null) {
            Contract c = ClientContracts.get(id);
            if (c != null && !c.title.isEmpty()) {
                return base + " \u00ab" + c.title + "\u00bb";
            }
        }
        return base;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        ClientTooltip.add(stack, tooltip);
    }
}
