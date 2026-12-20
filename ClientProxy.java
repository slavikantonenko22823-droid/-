package com.resourcecontracts.client;

import com.resourcecontracts.common.CommonProxy;
import com.resourcecontracts.common.contract.ClientContracts;
import com.resourcecontracts.common.resource.ClientResources;
import com.resourcecontracts.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Collections;

@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void runOnClient(Runnable r) {
        Minecraft.getMinecraft().addScheduledTask(r);
    }

    @SubscribeEvent
    public void onModels(ModelRegistryEvent e) {
        reg(ModItems.CONTRACT);
        reg(ModItems.CONTRACT_DESK_ITEM);
    }

    private static void reg(Item item) {
        ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        ClientContracts.clear();
        ClientResources.set(Collections.<ClientResources.Info>emptyList());
    }
}
