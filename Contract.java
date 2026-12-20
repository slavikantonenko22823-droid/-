package com.resourcecontracts.common.contract;

import com.resourcecontracts.util.NbtUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The authoritative contract record. Lives in {@link ContractManager} on the server; clients only get copies. */
public class Contract {
    public UUID id;
    public ContractStatus status = ContractStatus.DRAFT;

    public UUID creatorId;
    public String creatorName = "";

    public String title = "";
    public Party customer = new Party();
    public Party contractor = new Party();
    /** "Open contract": the contractor is not named, the first non-customer player who signs becomes the contractor. */
    public boolean open;

    public final List<Position> positions = new ArrayList<>();

    public long createdAt;
    public long activatedAt;
    public long finishedAt;
    /** Duration in hours counted from activation, 0 = unlimited. */
    public int durationHours;
    /** Absolute deadline (epoch millis), 0 = none. */
    public long deadline;

    public String penalty = "";
    public String special = "";

    /** Who broke the contract (BREACHED). */
    public UUID breachedBy;

    /** Delivered resources waiting to be claimed (server side only, never synced in full). */
    public final List<ItemStack> vault = new ArrayList<>();
    /** Deposited rewards waiting to be claimed. */
    public final List<ItemStack> escrow = new ArrayList<>();
    /** Client-side summaries (the lists above are not sent to clients). */
    public int vaultTotal;
    public int escrowTotal;

    /** Incremented on every change; used to sync and to refresh item tooltips. */
    public int version;

    public boolean isParty(UUID u) {
        return customer.is(u) || contractor.is(u);
    }

    public boolean isInvolved(UUID u) {
        return isParty(u) || (creatorId != null && creatorId.equals(u));
    }

    public boolean allDone() {
        if (positions.isEmpty()) {
            return false;
        }
        for (Position p : positions) {
            if (!p.done()) {
                return false;
            }
        }
        return true;
    }

    public String displayTitle() {
        return title == null || title.isEmpty() ? id.toString().substring(0, 8) : title;
    }

    // ------------------------------------------------------------------ NBT

    /** @param full include vault and escrow contents (disk format); otherwise only their totals (network / item snapshot). */
    public NBTTagCompound toNBT(boolean full) {
        NBTTagCompound t = new NBTTagCompound();
        t.setUniqueId("Id", id);
        t.setString("Status", status.name());
        if (creatorId != null) {
            t.setUniqueId("Creator", creatorId);
        }
        t.setString("CreatorName", creatorName);
        t.setString("Title", title);
        t.setTag("Customer", customer.write());
        t.setTag("Contractor", contractor.write());
        t.setBoolean("Open", open);
        t.setLong("Created", createdAt);
        t.setLong("Activated", activatedAt);
        t.setLong("Finished", finishedAt);
        t.setInteger("Hours", durationHours);
        t.setLong("Deadline", deadline);
        t.setString("Penalty", penalty);
        t.setString("Special", special);
        if (breachedBy != null) {
            t.setUniqueId("BreachedBy", breachedBy);
        }
        t.setInteger("Version", version);
        NBTTagList pl = new NBTTagList();
        for (Position p : positions) {
            pl.appendTag(p.write());
        }
        t.setTag("Positions", pl);
        if (full) {
            t.setTag("Vault", NbtUtil.writeStacks(vault));
            t.setTag("Escrow", NbtUtil.writeStacks(escrow));
        } else {
            t.setInteger("VaultTotal", NbtUtil.totalCount(vault));
            t.setInteger("EscrowTotal", NbtUtil.totalCount(escrow));
        }
        return t;
    }

    public static Contract fromNBT(NBTTagCompound t) {
        Contract c = new Contract();
        c.id = t.hasUniqueId("Id") ? t.getUniqueId("Id") : UUID.randomUUID();
        c.status = ContractStatus.parse(t.getString("Status"));
        if (t.hasUniqueId("Creator")) {
            c.creatorId = t.getUniqueId("Creator");
        }
        c.creatorName = t.getString("CreatorName");
        c.title = t.getString("Title");
        c.customer = Party.read(t.getCompoundTag("Customer"));
        c.contractor = Party.read(t.getCompoundTag("Contractor"));
        c.open = t.getBoolean("Open");
        c.createdAt = t.getLong("Created");
        c.activatedAt = t.getLong("Activated");
        c.finishedAt = t.getLong("Finished");
        c.durationHours = t.getInteger("Hours");
        c.deadline = t.getLong("Deadline");
        c.penalty = t.getString("Penalty");
        c.special = t.getString("Special");
        if (t.hasUniqueId("BreachedBy")) {
            c.breachedBy = t.getUniqueId("BreachedBy");
        }
        c.version = t.getInteger("Version");
        NBTTagList pl = t.getTagList("Positions", 10);
        for (int i = 0; i < pl.tagCount(); i++) {
            c.positions.add(Position.read(pl.getCompoundTagAt(i)));
        }
        if (t.hasKey("Vault")) {
            c.vault.addAll(NbtUtil.readStacks(t.getTagList("Vault", 10)));
        }
        if (t.hasKey("Escrow")) {
            c.escrow.addAll(NbtUtil.readStacks(t.getTagList("Escrow", 10)));
        }
        c.vaultTotal = t.hasKey("VaultTotal") ? t.getInteger("VaultTotal") : NbtUtil.totalCount(c.vault);
        c.escrowTotal = t.hasKey("EscrowTotal") ? t.getInteger("EscrowTotal") : NbtUtil.totalCount(c.escrow);
        return c;
    }
}
