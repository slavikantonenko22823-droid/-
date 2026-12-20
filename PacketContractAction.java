package com.resourcecontracts.network;

import com.resourcecontracts.common.contract.ContractService;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.UUID;

/** Client -> server: a button press. The acting player is always the packet sender, never a field of the packet. */
public class PacketContractAction implements IMessage {
    public enum Action {
        SIGN, CANCEL, TERMINATE, REOPEN, DELIVER, DEPOSIT, CLAIM
    }

    private long idMost;
    private long idLeast;
    private int action;

    public PacketContractAction() {
    }

    public PacketContractAction(UUID id, Action action) {
        this.idMost = id.getMostSignificantBits();
        this.idLeast = id.getLeastSignificantBits();
        this.action = action.ordinal();
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        idMost = buf.readLong();
        idLeast = buf.readLong();
        action = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(idMost);
        buf.writeLong(idLeast);
        buf.writeByte(action);
    }

    public static class Handler implements IMessageHandler<PacketContractAction, IMessage> {
        @Override
        public IMessage onMessage(final PacketContractAction msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Action[] all = Action.values();
                if (msg.action < 0 || msg.action >= all.length) {
                    return;
                }
                ContractService.handleAction(player, new UUID(msg.idMost, msg.idLeast), all[msg.action]);
            });
            return null;
        }
    }
}
