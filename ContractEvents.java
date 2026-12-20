package com.resourcecontracts.common;

import com.resourcecontracts.common.contract.Contract;
import com.resourcecontracts.common.contract.ContractManager;
import com.resourcecontracts.common.contract.ContractService;
import com.resourcecontracts.common.item.ItemContract;
import com.resourcecontracts.network.PacketHandler;
import com.resourcecontracts.network.PacketSyncContract;
import com.resourcecontracts.network.PacketSyncResources;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-side event glue: syncing, deadlines and the optional automatic tracking. */
public class ContractEvents {
    /** player -> (contract -> last version we sent), so inventory contracts are only re-sent when they change. */
    private final Map<UUID, Map<UUID, Integer>> sent = new HashMap<>();
    private int tickCounter;

    public static void broadcastResources(MinecraftServer s) {
        PacketSyncResources packet = new PacketSyncResources();
        for (EntityPlayerMP p : s.getPlayerList().getPlayers()) {
            PacketHandler.sendTo(packet, p);
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP p = (EntityPlayerMP) e.player;
        PacketHandler.sendTo(new PacketSyncResources(), p);
        MinecraftServer s = p.getServer();
        if (s == null) {
            return;
        }
        Map<UUID, Integer> map = new HashMap<>();
        sent.put(p.getUniqueID(), map);
        int n = 0;
        for (Contract c : ContractManager.get(s).involving(p.getUniqueID())) {
            if (n++ >= 200) {
                break;
            }
            PacketHandler.sendTo(new PacketSyncContract(c), p);
            map.put(c.id, c.version);
        }
        ContractService.remindPending(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        sent.remove(e.player.getUniqueID());
    }

    /** Every 2 s: send contracts held in the inventory (for tooltips) when they are new or changed. */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side != Side.SERVER || !(e.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP p = (EntityPlayerMP) e.player;
        if (p.ticksExisted % 40 != 7 || p.getServer() == null) {
            return;
        }
        ContractManager manager = ContractManager.get(p.getServer());
        Map<UUID, Integer> map = sent.computeIfAbsent(p.getUniqueID(), k -> new HashMap<>());
        for (ItemStack st : p.inventory.mainInventory) {
            syncHeld(p, manager, map, st);
        }
        for (ItemStack st : p.inventory.offHandInventory) {
            syncHeld(p, manager, map, st);
        }
    }

    private static void syncHeld(EntityPlayerMP p, ContractManager manager, Map<UUID, Integer> map, ItemStack st) {
        UUID id = ItemContract.getId(st);
        if (id == null) {
            return;
        }
        Contract c = manager.get(id);
        if (c == null || !ContractService.canView(p, c)) {
            return;
        }
        Integer last = map.get(id);
        if (last == null || last != c.version) {
            map.put(id, c.version);
            PacketHandler.sendTo(new PacketSyncContract(c), p);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        if (++tickCounter % 200 == 0) {
            MinecraftServer s = FMLCommonHandler.instance().getMinecraftServerInstance();
            if (s != null) {
                ContractService.tickDeadlines(s);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockEvent.BreakEvent e) {
        if (!ContractsConfig.autoTrackMining || e.isCanceled()) {
            return;
        }
        if (e.getPlayer() instanceof EntityPlayerMP && !(e.getPlayer() instanceof FakePlayer)
                && !e.getPlayer().capabilities.isCreativeMode) {
            ContractService.trackBlock((EntityPlayerMP) e.getPlayer(), e.getState());
        }
    }

    @SubscribeEvent
    public void onPickup(EntityItemPickupEvent e) {
        if (!ContractsConfig.autoTrackPickup || e.isCanceled()) {
            return;
        }
        if (!(e.getEntityPlayer() instanceof EntityPlayerMP) || e.getEntityPlayer() instanceof FakePlayer) {
            return;
        }
        EntityItem item = e.getItem();
        // items that a player dropped (thrower set) never count - prevents drop/pick-up farming
        if (item.getThrower() != null) {
            return;
        }
        ContractService.trackItem((EntityPlayerMP) e.getEntityPlayer(), item.getItem());
    }
}
