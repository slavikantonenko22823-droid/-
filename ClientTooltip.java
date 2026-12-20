package com.resourcecontracts.client;

import com.resourcecontracts.common.contract.ClientContracts;
import com.resourcecontracts.common.contract.Contract;
import com.resourcecontracts.common.contract.Party;
import com.resourcecontracts.common.contract.Position;
import com.resourcecontracts.common.item.ItemContract;
import com.resourcecontracts.util.TextUtil;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.List;
import java.util.UUID;

/** Item tooltip: status, both parties (nick, short UUID, signature time) and progress. */
@SideOnly(Side.CLIENT)
public final class ClientTooltip {
    private ClientTooltip() {
    }

    public static void add(ItemStack stack, List<String> tip) {
        UUID id = ItemContract.getId(stack);
        if (id == null) {
            tip.add(TextFormatting.GRAY + I18n.format("tooltip.resourcecontracts.blank"));
            return;
        }
        Contract c = ClientContracts.get(id);
        tip.add(TextFormatting.DARK_GRAY + "ID " + TextUtil.shortId(id));
        if (c == null) {
            tip.add(TextFormatting.GRAY + I18n.format("tooltip.resourcecontracts.not_loaded"));
            return;
        }
        tip.add(I18n.format("tooltip.resourcecontracts.status") + ": " + TextFormatting.YELLOW
                + I18n.format(c.status.langKey()));
        tip.add(party("tooltip.resourcecontracts.customer", c.customer, false));
        tip.add(party("tooltip.resourcecontracts.contractor", c.contractor, c.open));
        int shown = 0;
        for (Position p : c.positions) {
            if (shown++ >= 6) {
                break;
            }
            TextFormatting col = p.done() ? TextFormatting.GREEN : TextFormatting.WHITE;
            tip.add(TextFormatting.GRAY + " - " + col + ClientUtil.resourceName(p.key) + TextFormatting.GRAY + " "
                    + p.collected + "/" + p.required);
        }
    }

    private static String party(String labelKey, Party p, boolean open) {
        String label = TextFormatting.GRAY + I18n.format(labelKey) + ": " + TextFormatting.WHITE;
        if (!p.isSet()) {
            return label + (open ? I18n.format("gui.resourcecontracts.open_slot") : "-");
        }
        String signed = p.isSigned()
                ? TextFormatting.GREEN + TextUtil.formatTime(p.signedAt)
                : TextFormatting.RED + I18n.format("gui.resourcecontracts.not_signed");
        return label + p.name + TextFormatting.DARK_GRAY + " (" + TextUtil.shortId(p.uuid) + ") " + signed;
    }
}
