package com.resourcecontracts.network;

import com.resourcecontracts.common.contract.ContractService;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.UUID;

/**
 * Client -> server: new draft terms. Only raw user input is sent (names, keys, numbers); the server resolves
 * players, checks the resource keys against resources.json and re-validates every limit.
 */
public class PacketEditContract implements IMessage {
    private long idMost;
    private long idLeast;
    private NBTTagCompound data;

    public PacketEditContract() {
    }

    public PacketEditContract(UUID id, NBTTagCompound data) {
        this.idMost = id.getMostSignificantBits();
        this.idLeast = id.getLeastSignificantBits();
        this.data = data;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        idMost = buf.readLong();
        idLeast = buf.readLong();
        data = ByteBufUtils.readTag(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(idMost);
        buf.writeLong(idLeast);
        ByteBufUtils.writeTag(buf, data);
    }

    public static class Handler implements IMessageHandler<PacketEditContract, IMessage> {
        @Override
        public IMessage onMessage(final PacketEditContract msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (msg.data != null) {
                    ContractService.edit(player, new UUID(msg.idMost, msg.idLeast), msg.data);
                }
            });
            return null;
        }
    }
}
