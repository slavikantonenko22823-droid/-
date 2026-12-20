package com.resourcecontracts.network;

import com.resourcecontracts.ResourceContracts;
import com.resourcecontracts.common.resource.ClientResources;
import com.resourcecontracts.common.resource.ResourceConfig;
import com.resourcecontracts.common.resource.ResourceDef;
import com.resourcecontracts.common.resource.ResourceType;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayList;
import java.util.List;

/** Server -> client: the list of enabled resources (key, type, display name, icon) for the GUI. */
public class PacketSyncResources implements IMessage {
    private NBTTagCompound data;

    /** Builds the packet from the server's current resources.json. */
    public PacketSyncResources() {
        NBTTagList list = new NBTTagList();
        for (ResourceDef d : ResourceConfig.enabled()) {
            NBTTagCompound t = new NBTTagCompound();
            t.setString("Key", d.key);
            t.setInteger("Type", d.type.ordinal());
            t.setString("Name", d.name());
            t.setString("Icon", d.icon == null ? "" : d.icon);
            list.appendTag(t);
        }
        data = new NBTTagCompound();
        data.setTag("List", list);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        data = ByteBufUtils.readTag(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeTag(buf, data);
    }

    public static class Handler implements IMessageHandler<PacketSyncResources, IMessage> {
        @Override
        public IMessage onMessage(final PacketSyncResources msg, MessageContext ctx) {
            if (msg.data == null) {
                return null;
            }
            ResourceContracts.proxy.runOnClient(() -> {
                NBTTagList list = msg.data.getTagList("List", 10);
                List<ClientResources.Info> infos = new ArrayList<>();
                for (int i = 0; i < list.tagCount(); i++) {
                    NBTTagCompound t = list.getCompoundTagAt(i);
                    infos.add(new ClientResources.Info(t.getString("Key"), ResourceType.byOrdinal(t.getInteger("Type")),
                            t.getString("Name"), t.getString("Icon")));
                }
                ClientResources.set(infos);
            });
            return null;
        }
    }
}
