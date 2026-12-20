package com.resourcecontracts.common.contract;

import com.resourcecontracts.Reference;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side registry of all contracts (global, stored with the overworld). The item only holds the contract
 * UUID, so copying or forging the item can never create or alter a contract.
 */
public class ContractManager extends WorldSavedData {
    public static final String DATA_NAME = Reference.MODID + "_contracts";

    private final Map<UUID, Contract> contracts = new LinkedHashMap<>();

    public ContractManager() {
        super(DATA_NAME);
    }

    public ContractManager(String name) {
        super(name);
    }

    public static ContractManager get(MinecraftServer server) {
        MapStorage storage = server.getWorld(0).getMapStorage();
        ContractManager m = (ContractManager) storage.getOrLoadData(ContractManager.class, DATA_NAME);
        if (m == null) {
            m = new ContractManager();
            storage.setData(DATA_NAME, m);
        }
        return m;
    }

    // ------------------------------------------------------------------ access

    public Contract get(UUID id) {
        return id == null ? null : contracts.get(id);
    }

    public Collection<Contract> all() {
        return contracts.values();
    }

    /** Finds a contract by full UUID or by a unique prefix (at least 4 characters). */
    public Contract find(String idOrPrefix) {
        String s = idOrPrefix.trim().toLowerCase(Locale.ROOT);
        try {
            return contracts.get(UUID.fromString(s));
        } catch (IllegalArgumentException ignored) {
        }
        if (s.length() < 4) {
            return null;
        }
        Contract found = null;
        for (Contract c : contracts.values()) {
            if (c.id.toString().startsWith(s)) {
                if (found != null) {
                    return null; // ambiguous
                }
                found = c;
            }
        }
        return found;
    }

    public List<Contract> involving(UUID player) {
        List<Contract> out = new ArrayList<>();
        for (Contract c : contracts.values()) {
            if (c.isInvolved(player)) {
                out.add(c);
            }
        }
        return out;
    }

    public int countOpenCreatedBy(UUID player) {
        int n = 0;
        for (Contract c : contracts.values()) {
            if (player.equals(c.creatorId)
                    && (c.status == ContractStatus.DRAFT || c.status == ContractStatus.PENDING_SIGNATURE)) {
                n++;
            }
        }
        return n;
    }

    public Contract create(EntityPlayerMP creator) {
        Contract c = new Contract();
        c.id = UUID.randomUUID();
        while (contracts.containsKey(c.id)) {
            c.id = UUID.randomUUID();
        }
        c.creatorId = creator.getUniqueID();
        c.creatorName = creator.getName();
        c.customer.uuid = creator.getUniqueID();
        c.customer.name = creator.getName();
        c.createdAt = System.currentTimeMillis();
        contracts.put(c.id, c);
        markDirty();
        return c;
    }

    // ------------------------------------------------------------------ persistence

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        contracts.clear();
        NBTTagList list = nbt.getTagList("Contracts", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            Contract c = Contract.fromNBT(list.getCompoundTagAt(i));
            contracts.put(c.id, c);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (Contract c : contracts.values()) {
            list.appendTag(c.toNBT(true));
        }
        nbt.setTag("Contracts", list);
        return nbt;
    }
}
