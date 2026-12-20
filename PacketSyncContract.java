package com.resourcecontracts.network;

import com.resourcecontracts.ResourceContracts;
import com.resourcecontracts.common.contract.ClientContracts;
import com.resourcecontracts.common.contract.Contract;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Server -> client: a read-only copy of a contract (without vault / escrow contents). */
public class PacketSyncContract implements IMessage {
    private NBTTagCompound data;

    public PacketSyncContract() {
    }

    public PacketSyncContract(Contract c) {
        this.data = c.toNBT(false);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        data = ByteBufUtils.readTag(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeTag(buf, data);
    }

    public static class Handler implements IMessageHandler<PacketSyncContract, IMessage> {
        @Override
        public IMessage onMessage(final PacketSyncContract msg, MessageContext ctx) {
            if (msg.data == null) {
                return null;
            }
            ResourceContracts.proxy.runOnClient(() -> ClientContracts.put(Contract.fromNBT(msg.data)));
            return null;
        }
    }
}
