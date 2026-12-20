package com.resourcecontracts.common.contract;

import com.mojang.authlib.GameProfile;
import com.resourcecontracts.Reference;
import com.resourcecontracts.common.ContractsConfig;
import com.resourcecontracts.common.resource.ResourceConfig;
import com.resourcecontracts.common.resource.ResourceDef;
import com.resourcecontracts.common.resource.ResourceType;
import com.resourcecontracts.gui.ContainerContract;
import com.resourcecontracts.network.PacketContractAction.Action;
import com.resourcecontracts.network.PacketHandler;
import com.resourcecontracts.network.PacketSyncContract;
import com.resourcecontracts.util.ResourceMatcher;
import com.resourcecontracts.util.TextUtil;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * All contract rules live here and run on the logical server only. The client may ask for anything, the
 * service re-checks identity (the packet sender), status, ownership, resource keys, amounts and item contents.
 */
public final class ContractService {
    private static final String P = "msg.resourcecontracts.";

    private ContractService() {
    }

    // ================================================================== messages

    private static ITextComponent msg(TextFormatting color, String key, Object... args) {
        return new TextComponentTranslation(P + key, args).setStyle(new Style().setColor(color));
    }

    private static void err(EntityPlayerMP p, String key, Object... args) {
        p.sendStatusMessage(msg(TextFormatting.RED, key, args), true);
    }

    private static void ok(EntityPlayerMP p, String key, Object... args) {
        p.sendStatusMessage(msg(TextFormatting.GREEN, key, args), true);
    }

    /** Chat + ActionBar message to the creator and both parties (those that are online). */
    public static void notifyParties(MinecraftServer s, Contract c, ITextComponent message) {
        for (UUID u : involved(c)) {
            EntityPlayerMP p = s.getPlayerList().getPlayerByUUID(u);
            if (p != null) {
                p.sendMessage(message);
                p.sendStatusMessage(message, true);
            }
        }
    }

    private static Set<UUID> involved(Contract c) {
        Set<UUID> set = new LinkedHashSet<>();
        if (c.creatorId != null) {
            set.add(c.creatorId);
        }
        if (c.customer.uuid != null) {
            set.add(c.customer.uuid);
        }
        if (c.contractor.uuid != null) {
            set.add(c.contractor.uuid);
        }
        return set;
    }

    // ================================================================== visibility

    /** Who may receive a copy of the contract: parties, creator, ops, and anybody for a still-open contract. */
    public static boolean canView(EntityPlayerMP p, Contract c) {
        if (c.isInvolved(p.getUniqueID()) || p.canUseCommand(2, "contracts")) {
            return true;
        }
        return c.open && !c.contractor.isSet()
                && (c.status == ContractStatus.DRAFT || c.status == ContractStatus.PENDING_SIGNATURE);
    }

    // ================================================================== sync / persistence

    /** Marks the contract as changed: version++, save, push the new state to everyone involved. */
    public static void changed(MinecraftServer s, Contract c) {
        c.version++;
        ContractManager.get(s).markDirty();
        sync(s, c);
    }

    public static void sync(MinecraftServer s, Contract c) {
        PacketSyncContract packet = new PacketSyncContract(c);
        for (UUID u : involved(c)) {
            EntityPlayerMP p = s.getPlayerList().getPlayerByUUID(u);
            if (p != null) {
                PacketHandler.sendTo(packet, p);
            }
        }
    }

    // ================================================================== dispatch

    public static void handleAction(EntityPlayerMP p, UUID id, Action action) {
        MinecraftServer s = p.getServer();
        if (s == null) {
            return;
        }
        Contract c = ContractManager.get(s).get(id);
        if (c == null) {
            err(p, "not_found");
            return;
        }
        switch (action) {
            case SIGN:
                sign(p, c);
                break;
            case CANCEL:
                cancel(p, c);
                break;
            case TERMINATE:
                terminate(p, c);
                break;
            case REOPEN:
                reopen(p, c);
                break;
            case CLAIM:
                claim(p, c);
                break;
            case DELIVER:
            case DEPOSIT: {
                if (!(p.openContainer instanceof ContainerContract)) {
                    err(p, "bad_container");
                    return;
                }
                ContainerContract cc = (ContainerContract) p.openContainer;
                if (!id.equals(cc.getContractId())) {
                    err(p, "bad_container");
                    return;
                }
                if (action == Action.DELIVER) {
                    deliver(p, c, cc.getDeliveryHandler(), cc.firstDeliverySlot(), cc.lastDeliverySlot());
                } else {
                    deposit(p, c, cc.getDeliveryHandler(), cc.firstDeliverySlot(), cc.lastDeliverySlot());
                }
                cc.detectAndSendChanges();
                break;
            }
            default:
                break;
        }
    }

    // ================================================================== editing (DRAFT)

    /** Resolves a nick (online player or the server's profile / name-history cache) or a UUID. Returns null on failure. */
    private static Party resolveParty(MinecraftServer s, String input) {
        Party party = new Party();
        if (input.isEmpty()) {
            return party;
        }
        EntityPlayerMP online = s.getPlayerList().getPlayerByUsername(input);
        if (online != null) {
            party.uuid = online.getUniqueID();
            party.name = online.getName();
            return party;
        }
        UUID uuid = null;
        try {
            uuid = UUID.fromString(input);
        } catch (IllegalArgumentException ignored) {
        }
        if (uuid != null) {
            EntityPlayerMP byId = s.getPlayerList().getPlayerByUUID(uuid);
            GameProfile gp = byId != null ? byId.getGameProfile() : s.getPlayerProfileCache().getProfileByUUID(uuid);
            if (gp == null) {
                return null;
            }
            party.uuid = uuid;
            party.name = gp.getName() == null ? input : gp.getName();
            return party;
        }
        GameProfile gp = s.getPlayerProfileCache().getGameProfileForUsername(input);
        if (gp == null || gp.getId() == null) {
            return null;
        }
        party.uuid = gp.getId();
        party.name = gp.getName() == null ? input : gp.getName();
        return party;
    }

    public static void edit(EntityPlayerMP p, UUID id, NBTTagCompound d) {
        MinecraftServer s = p.getServer();
        if (s == null) {
            return;
        }
        Contract c = ContractManager.get(s).get(id);
        if (c == null) {
            err(p, "not_found");
            return;
        }
        if (c.status != ContractStatus.DRAFT) {
            err(p, "not_draft");
            return;
        }
        if (!p.getUniqueID().equals(c.creatorId)) {
            err(p, "not_creator");
            return;
        }

        String title = TextUtil.clean(d.getString("Title"), Reference.MAX_TITLE);
        String customerIn = TextUtil.clean(d.getString("Customer"), Reference.MAX_NAME);
        String contractorIn = TextUtil.clean(d.getString("Contractor"), Reference.MAX_NAME);
        boolean open = d.getBoolean("Open");
        int hours = d.getInteger("Hours");
        String penalty = TextUtil.clean(d.getString("Penalty"), Reference.MAX_TEXT);
        String special = TextUtil.clean(d.getString("Special"), Reference.MAX_TEXT);

        if (hours < 0 || hours > ContractsConfig.maxDurationHours) {
            err(p, "bad_duration", ContractsConfig.maxDurationHours);
            return;
        }

        NBTTagList pl = d.getTagList("Positions", 10);
        if (pl.tagCount() > Reference.MAX_POSITIONS) {
            err(p, "too_many_positions", Reference.MAX_POSITIONS);
            return;
        }
        List<Position> positions = new ArrayList<>();
        for (int i = 0; i < pl.tagCount(); i++) {
            NBTTagCompound t = pl.getCompoundTagAt(i);
            String key = TextUtil.clean(t.getString("Key"), 64);
            ResourceDef def = ResourceConfig.get(key);
            if (def == null || !def.enabled) {
                err(p, "unknown_resource", key);
                return;
            }
            long required = t.getLong("Required");
            if (required < 1 || required > ContractsConfig.maxRequired) {
                err(p, "bad_amount", ContractsConfig.maxRequired);
                return;
            }
            Position pos = new Position();
            pos.key = def.key;
            pos.kind = PositionKind.of(def.type);
            pos.required = required;
            pos.collected = 0;

            String rewardItem = TextUtil.clean(t.getString("RewardItem"), 80);
            if (!rewardItem.isEmpty()) {
                int meta = t.getInteger("RewardMeta");
                int count = t.getInteger("RewardCount");
                Item item;
                try {
                    item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(rewardItem));
                } catch (Exception e) {
                    item = null;
                }
                if (item == null || item == Items.AIR || meta < 0 || meta > OreDictionary.WILDCARD_VALUE
                        || count < 1 || count > 100000) {
                    err(p, "bad_reward", rewardItem);
                    return;
                }
                pos.rewardItem = item.getRegistryName().toString();
                pos.rewardMeta = meta;
                pos.rewardCount = count;
            }
            positions.add(pos);
        }

        Party customer = resolveParty(s, customerIn);
        if (customer == null) {
            err(p, "player_not_found", customerIn);
            return;
        }
        Party contractor = resolveParty(s, contractorIn);
        if (contractor == null) {
            err(p, "player_not_found", contractorIn);
            return;
        }

        c.title = title;
        c.customer = customer;
        c.contractor = contractor;
        c.open = open && !contractor.isSet();
        c.durationHours = hours;
        c.penalty = penalty;
        c.special = special;
        c.positions.clear();
        c.positions.addAll(positions);
        changed(s, c);
        ok(p, "saved");
    }

    // ================================================================== signing / lifecycle

    private static String incompleteReason(Contract c) {
        if (!c.customer.isSet()) {
            return "no_customer";
        }
        if (c.positions.isEmpty()) {
            return "no_positions";
        }
        if (!c.contractor.isSet() && !c.open) {
            return "no_contractor";
        }
        return null;
    }

    public static void sign(EntityPlayerMP p, Contract c) {
        MinecraftServer s = p.getServer();
        if (c.status != ContractStatus.DRAFT && c.status != ContractStatus.PENDING_SIGNATURE) {
            err(p, "cannot_sign");
            return;
        }
        String reason = incompleteReason(c);
        if (reason != null) {
            err(p, reason);
            return;
        }
        UUID u = p.getUniqueID();
        boolean asCustomer = c.customer.is(u);
        boolean asContractor = c.contractor.is(u);
        if (!asCustomer && !asContractor) {
            if (c.open && !c.contractor.isSet() && !u.equals(c.customer.uuid)) {
                c.contractor.uuid = u;
                c.contractor.name = p.getName();
                asContractor = true;
            } else {
                err(p, "not_party");
                return;
            }
        }
        if (asCustomer && asContractor && !ContractsConfig.allowSelfContract) {
            err(p, "self_contract");
            return;
        }

        long now = System.currentTimeMillis();
        boolean did = false;
        if (asCustomer && !c.customer.isSigned()) {
            c.customer.signedAt = now;
            c.customer.name = p.getName();
            did = true;
        }
        if (asContractor && !c.contractor.isSigned()) {
            c.contractor.signedAt = now;
            c.contractor.name = p.getName();
            did = true;
        }
        if (!did) {
            err(p, "already_signed");
            return;
        }

        if (c.customer.isSigned() && c.contractor.isSigned()) {
            c.status = ContractStatus.ACTIVE;
            c.activatedAt = now;
            c.deadline = c.durationHours > 0 ? now + c.durationHours * 3_600_000L : 0;
            changed(s, c);
            notifyParties(s, c, msg(TextFormatting.GREEN, "activated", c.displayTitle()));
        } else {
            c.status = ContractStatus.PENDING_SIGNATURE;
            changed(s, c);
            notifyParties(s, c, msg(TextFormatting.YELLOW, "signed_by", p.getName(), c.displayTitle()));
        }
    }

    public static void cancel(EntityPlayerMP p, Contract c) {
        MinecraftServer s = p.getServer();
        if (c.status != ContractStatus.DRAFT && c.status != ContractStatus.PENDING_SIGNATURE) {
            err(p, "cannot_cancel");
            return;
        }
        if (!c.isInvolved(p.getUniqueID())) {
            err(p, "not_party");
            return;
        }
        c.status = ContractStatus.CANCELLED;
        c.finishedAt = System.currentTimeMillis();
        changed(s, c);
        notifyParties(s, c, msg(TextFormatting.GRAY, "cancelled", c.displayTitle(), p.getName()));
    }

    /** "Расторжение": either party can break an ACTIVE contract; the other party then claims everything. */
    public static void terminate(EntityPlayerMP p, Contract c) {
        MinecraftServer s = p.getServer();
        if (c.status != ContractStatus.ACTIVE) {
            err(p, "cannot_terminate");
            return;
        }
        if (!c.isParty(p.getUniqueID())) {
            err(p, "not_party");
            return;
        }
        breach(s, c, p.getUniqueID(), p.getName());
    }

    private static void breach(MinecraftServer s, Contract c, UUID by, String byName) {
        c.status = ContractStatus.BREACHED;
        c.breachedBy = by;
        c.finishedAt = System.currentTimeMillis();
        changed(s, c);
        notifyParties(s, c, msg(TextFormatting.RED, "breached", c.displayTitle(), byName));
    }

    /** Creator takes a PENDING contract back to DRAFT; all signatures are reset. */
    public static void reopen(EntityPlayerMP p, Contract c) {
        MinecraftServer s = p.getServer();
        if (c.status != ContractStatus.PENDING_SIGNATURE) {
            err(p, "cannot_reopen");
            return;
        }
        if (!p.getUniqueID().equals(c.creatorId)) {
            err(p, "not_creator");
            return;
        }
        c.customer.signedAt = 0;
        c.contractor.signedAt = 0;
        if (c.open) {
            c.contractor.clear();
        }
        c.status = ContractStatus.DRAFT;
        changed(s, c);
        notifyParties(s, c, msg(TextFormatting.YELLOW, "reopened", c.displayTitle()));
    }

    /** Called periodically: ACTIVE contracts past their deadline are breached by the contractor. */
    public static void tickDeadlines(MinecraftServer s) {
        long now = System.currentTimeMillis();
        List<Contract> expired = new ArrayList<>();
        for (Contract c : ContractManager.get(s).all()) {
            if (c.status == ContractStatus.ACTIVE && c.deadline > 0 && now > c.deadline) {
                expired.add(c);
            }
        }
        for (Contract c : expired) {
            breach(s, c, c.contractor.uuid, c.contractor.name);
        }
    }

    // ================================================================== delivery

    private static void complete(MinecraftServer s, Contract c) {
        c.status = ContractStatus.COMPLETED;
        c.finishedAt = System.currentTimeMillis();
        notifyParties(s, c, msg(TextFormatting.AQUA, "completed", c.displayTitle()));
    }

    public static void deliver(EntityPlayerMP p, Contract c, IItemHandler inv, int from, int to) {
        MinecraftServer s = p.getServer();
        if (c.status != ContractStatus.ACTIVE) {
            err(p, "not_active");
            return;
        }
        if (!c.contractor.is(p.getUniqueID())) {
            err(p, "not_contractor");
            return;
        }
        if (c.deadline > 0 && System.currentTimeMillis() > c.deadline) {
            breach(s, c, c.contractor.uuid, c.contractor.name);
            return;
        }

        int accepted = 0;
        boolean vaultFull = false;
        for (int slot = from; slot <= to && !vaultFull; slot++) {
            for (Position pos : c.positions) {
                ItemStack st = inv.getStackInSlot(slot);
                if (st.isEmpty()) {
                    break;
                }
                if (pos.done()) {
                    continue;
                }
                ResourceDef def = ResourceConfig.get(pos.key);
                if (def == null || def.type != pos.kind.resourceType) {
                    continue;
                }
                long per = ResourceMatcher.unitsPerItem(def, st);
                if (per <= 0) {
                    continue;
                }
                long remaining = pos.required - pos.collected;
                long itemsNeeded = (remaining + per - 1) / per;
                int n = (int) Math.min(st.getCount(), itemsNeeded);
                ItemStack taken = inv.extractItem(slot, n, false);
                if (taken.isEmpty()) {
                    continue;
                }
                ItemStack left = addToList(c.vault, taken, ContractsConfig.maxVaultStacks);
                if (!left.isEmpty()) {
                    ItemStack rest = inv.insertItem(slot, left, false);
                    if (!rest.isEmpty()) {
                        ItemHandlerHelper.giveItemToPlayer(p, rest);
                    }
                    vaultFull = true;
                }
                int took = taken.getCount() - left.getCount();
                if (took > 0) {
                    pos.collected = Math.min(pos.required, pos.collected + per * took);
                    accepted += took;
                }
                if (vaultFull) {
                    break;
                }
            }
        }

        if (accepted == 0) {
            err(p, vaultFull ? "vault_full" : "nothing_accepted");
            return;
        }
        boolean done = c.allDone();
        if (done) {
            complete(s, c);
        }
        changed(s, c);
        if (!done) {
            notifyParties(s, c, msg(TextFormatting.GREEN, "delivered", accepted, c.displayTitle(), progressPercent(c)));
        }
        if (vaultFull) {
            err(p, "vault_full");
        }
    }

    private static int progressPercent(Contract c) {
        long req = 0;
        long got = 0;
        for (Position pos : c.positions) {
            req += pos.required;
            got += Math.min(pos.collected, pos.required);
        }
        return req == 0 ? 0 : (int) (got * 100 / req);
    }

    // ================================================================== reward escrow / claiming

    private static boolean rewardMatches(Position pos, ItemStack st) {
        Item item = pos.rewardItemObject();
        return item != null && item == st.getItem()
                && (pos.rewardMeta == OreDictionary.WILDCARD_VALUE || pos.rewardMeta == st.getMetadata());
    }

    public static void deposit(EntityPlayerMP p, Contract c, IItemHandler inv, int from, int to) {
        MinecraftServer s = p.getServer();
        if (c.status != ContractStatus.ACTIVE) {
            err(p, "not_active");
            return;
        }
        if (!c.customer.is(p.getUniqueID())) {
            err(p, "not_customer");
            return;
        }
        int deposited = 0;
        for (int slot = from; slot <= to; slot++) {
            ItemStack st = inv.getStackInSlot(slot);
            if (st.isEmpty() || st.hasTagCompound()) {
                continue;
            }
            long need = 0;
            for (Position pos : c.positions) {
                if (rewardMatches(pos, st)) {
                    need += pos.rewardCount;
                }
            }
            long have = 0;
            for (ItemStack e : c.escrow) {
                if (e.getItem() == st.getItem() && e.getMetadata() == st.getMetadata()) {
                    have += e.getCount();
                }
            }
            long missing = need - have;
            if (missing <= 0) {
                continue;
            }
            int n = (int) Math.min(st.getCount(), missing);
            ItemStack taken = inv.extractItem(slot, n, false);
            if (taken.isEmpty()) {
                continue;
            }
            ItemStack left = addToList(c.escrow, taken, ContractsConfig.maxVaultStacks);
            if (!left.isEmpty()) {
                ItemStack rest = inv.insertItem(slot, left, false);
                if (!rest.isEmpty()) {
                    ItemHandlerHelper.giveItemToPlayer(p, rest);
                }
            }
            deposited += taken.getCount() - left.getCount();
        }
        if (deposited == 0) {
            err(p, "deposit_none");
            return;
        }
        changed(s, c);
        notifyParties(s, c, msg(TextFormatting.GREEN, "deposited", deposited, c.displayTitle()));
    }

    /**
     * Claim rules (prevent either side from scamming the other):
     * COMPLETED: customer takes the delivered goods, contractor takes the reward escrow.
     * BREACHED:  the party that did NOT break the contract takes goods and escrow.
     * CANCELLED: the customer takes back any escrow.
     */
    public static void claim(EntityPlayerMP p, Contract c) {
        MinecraftServer s = p.getServer();
        UUID u = p.getUniqueID();
        boolean isCustomer = c.customer.is(u);
        boolean isContractor = c.contractor.is(u);
        if (!isCustomer && !isContractor) {
            err(p, "not_party");
            return;
        }
        boolean innocent = (isCustomer || isContractor) && !u.equals(c.breachedBy);
        boolean takeVault = false;
        boolean takeEscrow = false;
        switch (c.status) {
            case COMPLETED:
                takeVault = isCustomer;
                takeEscrow = isContractor;
                break;
            case BREACHED:
                takeVault = innocent;
                takeEscrow = innocent;
                break;
            case CANCELLED:
                takeEscrow = isCustomer;
                break;
            default:
                break;
        }
        int given = 0;
        if (takeVault) {
            given += moveToPlayer(p, c.vault);
        }
        if (takeEscrow) {
            given += moveToPlayer(p, c.escrow);
        }
        if (given == 0) {
            err(p, "claim_none");
            return;
        }
        changed(s, c);
        ok(p, "claimed", given);
    }

    private static int moveToPlayer(EntityPlayerMP p, List<ItemStack> list) {
        int n = 0;
        for (ItemStack st : list) {
            n += st.getCount();
            ItemHandlerHelper.giveItemToPlayer(p, st.copy());
        }
        list.clear();
        return n;
    }

    /** Merges {@code in} into the list (stacking where possible); returns what did not fit. */
    public static ItemStack addToList(List<ItemStack> list, ItemStack in, int maxEntries) {
        ItemStack rem = in.copy();
        for (ItemStack e : list) {
            if (rem.isEmpty()) {
                break;
            }
            if (ItemHandlerHelper.canItemStacksStack(e, rem)) {
                int space = e.getMaxStackSize() - e.getCount();
                if (space > 0) {
                    int m = Math.min(space, rem.getCount());
                    e.grow(m);
                    rem.shrink(m);
                }
            }
        }
        while (!rem.isEmpty() && list.size() < maxEntries) {
            int m = Math.min(rem.getMaxStackSize(), rem.getCount());
            ItemStack n = rem.copy();
            n.setCount(m);
            list.add(n);
            rem.shrink(m);
        }
        return rem;
    }

    // ================================================================== optional auto tracking

    /** Called when a contractor mines a block (only when autoTrackMining is enabled). */
    public static void trackBlock(EntityPlayerMP p, IBlockState state) {
        track(p, null, state);
    }

    /** Called when a contractor picks up an item (only when autoTrackPickup is enabled). */
    public static void trackItem(EntityPlayerMP p, ItemStack stack) {
        track(p, stack, null);
    }

    private static void track(EntityPlayerMP p, ItemStack stack, IBlockState state) {
        MinecraftServer s = p.getServer();
        if (s == null) {
            return;
        }
        UUID u = p.getUniqueID();
        for (Contract c : new ArrayList<>(ContractManager.get(s).all())) {
            if (c.status != ContractStatus.ACTIVE || !c.contractor.is(u)) {
                continue;
            }
            boolean changed = false;
            for (Position pos : c.positions) {
                if (pos.done()) {
                    continue;
                }
                ResourceDef def = ResourceConfig.get(pos.key);
                if (def == null || def.type != pos.kind.resourceType) {
                    continue;
                }
                long add = 0;
                if (state != null && def.type == ResourceType.BLOCK && ResourceMatcher.matchesBlock(def, state)) {
                    add = 1;
                } else if (stack != null && def.type == ResourceType.ITEM) {
                    add = ResourceMatcher.unitsPerItem(def, stack) > 0 ? stack.getCount() : 0;
                }
                if (add > 0) {
                    pos.collected = Math.min(pos.required, pos.collected + add);
                    changed = true;
                }
            }
            if (changed) {
                boolean done = c.allDone();
                if (done) {
                    complete(s, c);
                }
                changed(s, c);
                if (!done) {
                    p.sendStatusMessage(msg(TextFormatting.GREEN, "progress", c.displayTitle(), progressPercent(c)), true);
                }
            }
        }
    }

    // ================================================================== login reminder

    public static void remindPending(EntityPlayerMP p) {
        MinecraftServer s = p.getServer();
        if (s == null) {
            return;
        }
        int n = 0;
        for (Contract c : ContractManager.get(s).all()) {
            if (c.status == ContractStatus.PENDING_SIGNATURE) {
                boolean waiting = (c.customer.is(p.getUniqueID()) && !c.customer.isSigned())
                        || (c.contractor.is(p.getUniqueID()) && !c.contractor.isSigned());
                if (waiting) {
                    n++;
                }
            }
        }
        if (n > 0) {
            p.sendMessage(msg(TextFormatting.YELLOW, "pending_reminder", n));
        }
    }

    /** Plain text used by commands. */
    public static ITextComponent text(String s) {
        return new TextComponentString(s);
    }
}
