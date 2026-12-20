package com.resourcecontracts.common;

import com.resourcecontracts.common.contract.Contract;
import com.resourcecontracts.common.contract.ContractManager;
import com.resourcecontracts.common.contract.Party;
import com.resourcecontracts.common.contract.Position;
import com.resourcecontracts.common.resource.ResourceConfig;
import com.resourcecontracts.common.resource.ResourceDef;
import com.resourcecontracts.registry.ModItems;
import com.resourcecontracts.util.ResourceMatcher;
import com.resourcecontracts.util.TextUtil;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * /contracts list [all] | inspect &lt;id&gt; | reload | give [player].
 * Output is plain English on purpose: the dedicated server console has no mod language files.
 */
public class CommandContracts extends CommandBase {
    @Override
    public String getName() {
        return "contracts";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/contracts <list [all] | inspect <id> | reload | give [player]>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    private static boolean isOp(ICommandSender s) {
        return s.canUseCommand(2, "contracts");
    }

    private static void say(ICommandSender s, String text, TextFormatting color) {
        TextComponentString c = new TextComponentString(text);
        c.getStyle().setColor(color);
        s.sendMessage(c);
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) {
            throw new WrongUsageException(getUsage(sender));
        }
        switch (args[0].toLowerCase()) {
            case "list":
                list(server, sender, args);
                break;
            case "inspect":
                inspect(server, sender, args);
                break;
            case "reload":
                reload(server, sender);
                break;
            case "give":
                give(server, sender, args);
                break;
            default:
                throw new WrongUsageException(getUsage(sender));
        }
    }

    private void list(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        ContractManager m = ContractManager.get(server);
        boolean all = args.length > 1 && args[1].equalsIgnoreCase("all");
        List<Contract> out = new ArrayList<>();
        if (sender instanceof EntityPlayerMP && !all) {
            out.addAll(m.involving(((EntityPlayerMP) sender).getUniqueID()));
        } else {
            if (!isOp(sender)) {
                throw new CommandException("commands.generic.permission");
            }
            out.addAll(m.all());
        }
        if (out.isEmpty()) {
            say(sender, "No contracts.", TextFormatting.GRAY);
            return;
        }
        say(sender, "Contracts (" + out.size() + "):", TextFormatting.GOLD);
        int shown = 0;
        for (Contract c : out) {
            if (shown++ >= 50) {
                say(sender, "... and " + (out.size() - 50) + " more", TextFormatting.GRAY);
                break;
            }
            say(sender, TextUtil.shortId(c.id) + "  " + c.status + "  \"" + c.displayTitle() + "\"  "
                    + nameOf(c.customer) + " -> " + (c.open && !c.contractor.isSet() ? "<open>" : nameOf(c.contractor)),
                    TextFormatting.WHITE);
        }
    }

    private static String nameOf(Party p) {
        return p.isSet() ? p.name : "-";
    }

    private void inspect(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 2) {
            throw new WrongUsageException("/contracts inspect <id>");
        }
        Contract c = ContractManager.get(server).find(args[1]);
        if (c == null) {
            throw new CommandException("Contract not found (or the id prefix is ambiguous): " + args[1]);
        }
        if (sender instanceof EntityPlayerMP) {
            EntityPlayerMP p = (EntityPlayerMP) sender;
            if (!isOp(sender) && !c.isInvolved(p.getUniqueID())) {
                throw new CommandException("commands.generic.permission");
            }
        }
        TextFormatting h = TextFormatting.GOLD;
        say(sender, "Contract " + c.id + " \"" + c.displayTitle() + "\"", h);
        say(sender, "Status: " + c.status + (c.open ? " (open)" : "") + ", version " + c.version, TextFormatting.WHITE);
        say(sender, "Creator: " + c.creatorName + " " + c.creatorId, TextFormatting.WHITE);
        say(sender, "Customer:   " + party(c.customer), TextFormatting.WHITE);
        say(sender, "Contractor: " + party(c.contractor), TextFormatting.WHITE);
        say(sender, "Created: " + TextUtil.formatTime(c.createdAt) + "  Activated: " + TextUtil.formatTime(c.activatedAt)
                + "  Deadline: " + TextUtil.formatTime(c.deadline) + "  Finished: " + TextUtil.formatTime(c.finishedAt),
                TextFormatting.GRAY);
        if (!c.penalty.isEmpty()) {
            say(sender, "Penalty: " + c.penalty, TextFormatting.GRAY);
        }
        if (!c.special.isEmpty()) {
            say(sender, "Special: " + c.special, TextFormatting.GRAY);
        }
        for (Position p : c.positions) {
            ResourceDef d = ResourceConfig.get(p.key);
            say(sender, " - " + p.key + " [" + p.kind + "] " + p.collected + "/" + p.required
                    + (d != null ? "  (" + ResourceMatcher.describe(d) + ")" : "  (missing from resources.json)")
                    + (p.hasReward() ? "  reward " + p.rewardCount + "x " + p.rewardItem + "@" + p.rewardMeta : ""),
                    TextFormatting.WHITE);
        }
        say(sender, "Held delivered items: " + totalOf(c.vault) + ", escrowed reward items: " + totalOf(c.escrow),
                TextFormatting.GRAY);
    }

    private static int totalOf(List<ItemStack> l) {
        int n = 0;
        for (ItemStack s : l) {
            n += s.getCount();
        }
        return n;
    }

    private static String party(Party p) {
        if (!p.isSet()) {
            return "-";
        }
        return p.name + " " + p.uuid + "  signed: " + (p.isSigned() ? TextUtil.formatTime(p.signedAt) : "no");
    }

    private void reload(MinecraftServer server, ICommandSender sender) throws CommandException {
        if (!isOp(sender)) {
            throw new CommandException("commands.generic.permission");
        }
        String error = ResourceConfig.reload();
        if (error != null) {
            say(sender, "resources.json is invalid, the previous config stays active: " + error, TextFormatting.RED);
            return;
        }
        ContractEvents.broadcastResources(server);
        say(sender, "Reloaded resources.json: " + ResourceConfig.size() + " resources.", TextFormatting.GREEN);
    }

    private void give(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!isOp(sender)) {
            throw new CommandException("commands.generic.permission");
        }
        EntityPlayerMP target = args.length > 1 ? getPlayer(server, sender, args[1]) : getCommandSenderAsPlayer(sender);
        ItemHandlerHelper.giveItemToPlayer(target, new ItemStack(ModItems.CONTRACT));
        say(sender, "Gave a blank contract to " + target.getName() + ".", TextFormatting.GREEN);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
                                          @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "list", "inspect", "reload", "give");
        }
        if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "list":
                    return getListOfStringsMatchingLastWord(args, "all");
                case "give":
                    return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
                case "inspect": {
                    List<String> ids = new ArrayList<>();
                    UUID self = sender instanceof EntityPlayerMP ? ((EntityPlayerMP) sender).getUniqueID() : null;
                    for (Contract c : ContractManager.get(server).all()) {
                        if (self == null || isOp(sender) || c.isInvolved(self)) {
                            ids.add(c.id.toString().substring(0, 8));
                        }
                    }
                    return getListOfStringsMatchingLastWord(args, ids);
                }
                default:
                    break;
            }
        }
        return Collections.emptyList();
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        return args.length > 0 && args[0].equalsIgnoreCase("give") && index == 1;
    }
}
