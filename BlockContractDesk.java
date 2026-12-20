package com.resourcecontracts.common.block;

import com.resourcecontracts.Reference;
import com.resourcecontracts.ResourceContracts;
import com.resourcecontracts.gui.GuiHandler;
import com.resourcecontracts.registry.ModTab;
import com.resourcecontracts.registry.TileContractDesk;
import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;

public class BlockContractDesk extends Block implements ITileEntityProvider {
    public BlockContractDesk() {
        super(Material.WOOD);
        setRegistryName(Reference.MODID, "contract_desk");
        setUnlocalizedName(Reference.MODID + ".contract_desk");
        setCreativeTab(ModTab.TAB);
        setHardness(2.5F);
        setResistance(10F);
        setSoundType(net.minecraft.block.SoundType.WOOD);
        setHarvestLevel("axe", 0);
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileContractDesk();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (!world.isRemote) {
            player.openGui(ResourceContracts.instance, GuiHandler.GUI_DESK, world, pos.getX(), pos.getY(), pos.getZ());
        }
        return true;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileContractDesk) {
            ItemStack stack = ((TileContractDesk) te).contractSlot.getStackInSlot(0);
            if (!stack.isEmpty()) {
                InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
        super.breakBlock(world, pos, state);
    }
}
