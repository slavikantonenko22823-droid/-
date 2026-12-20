package com.resourcecontracts.network;

import com.resourcecontracts.Reference;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

public final class PacketHandler {
    public static final SimpleNetworkWrapper NET = NetworkRegistry.INSTANCE.newSimpleChannel(Reference.MODID);

    private PacketHandler() {
    }

    public static void init() {
        int id = 0;
        // server -> client
        NET.registerMessage(PacketSyncContract.Handler.class, PacketSyncContract.class, id++, Side.CLIENT);
        NET.registerMessage(PacketSyncResources.Handler.class, PacketSyncResources.class, id++, Side.CLIENT);
        // client -> server (always validated by ContractService)
        NET.registerMessage(PacketEditContract.Handler.class, PacketEditContract.class, id++, Side.SERVER);
        NET.registerMessage(PacketContractAction.Handler.class, PacketContractAction.class, id++, Side.SERVER);
    }

    public static void sendTo(IMessage msg, EntityPlayerMP player) {
        NET.sendTo(msg, player);
    }

    public static void sendToServer(IMessage msg) {
        NET.sendToServer(msg);
    }
}
