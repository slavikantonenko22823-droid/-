package com.resourcecontracts.gui;

import com.resourcecontracts.Reference;
import com.resourcecontracts.client.ClientUtil;
import com.resourcecontracts.common.contract.ClientContracts;
import com.resourcecontracts.common.contract.Contract;
import com.resourcecontracts.common.contract.ContractStatus;
import com.resourcecontracts.common.contract.Party;
import com.resourcecontracts.common.contract.Position;
import com.resourcecontracts.common.resource.ClientResources;
import com.resourcecontracts.network.PacketContractAction;
import com.resourcecontracts.network.PacketContractAction.Action;
import com.resourcecontracts.network.PacketEditContract;
import com.resourcecontracts.network.PacketHandler;
import com.resourcecontracts.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One screen for everything: read-only view with sign / cancel / terminate / deliver / deposit / claim buttons,
 * and (DRAFT + creator only) an edit panel. The screen never changes anything itself, it only sends requests;
 * the server validates and answers with a fresh copy of the contract.
 */
@SideOnly(Side.CLIENT)
public class GuiContractScreen extends GuiContainer {
    private static final int W = 256;
    private static final int H = 244;

    private static final int B_SIGN = 0, B_EDIT = 1, B_REOPEN = 2, B_CANCEL = 3, B_TERMINATE = 4,
            B_DELIVER = 5, B_DEPOSIT = 6, B_CLAIM = 7,
            B_SAVE = 10, B_BACK = 11, B_ADD = 12, B_REMOVE = 13, B_OPEN = 14, B_ROW = 20;

    private static final int POS_Y = 76;
    private static final int POS_H = 11;

    private final ContainerContract cc;
    private boolean edit;
    private String builtState = "";

    // ---- edit model (survives window resizes)
    private String mTitle = "", mCustomer = "", mContractor = "", mHours = "0", mPenalty = "", mSpecial = "";
    private boolean mOpen;

    private static class Row {
        String key = "";
        String amount = "1";
        String rewardItem = "";
        String rewardCount = "";
        GuiTextField fAmount, fRewardItem, fRewardCount;
        GuiButton button;
    }

    private final List<Row> rows = new ArrayList<>();
    private final List<GuiTextField> fields = new ArrayList<>();
    private GuiTextField fTitle, fCustomer, fContractor, fHours, fPenalty, fSpecial;

    public GuiContractScreen(ContainerContract container) {
        super(container);
        this.cc = container;
        this.xSize = W;
        this.ySize = H;
    }

    private Contract contract() {
        return ClientContracts.get(cc.getContractId());
    }

    private UUID me() {
        return mc.player.getUniqueID();
    }

    // ================================================================== lifecycle

    @Override
    public void initGui() {
        super.initGui();
        Keyboard.enableRepeatEvents(true);
        buildAll();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        for (GuiTextField f : fields) {
            f.updateCursorCounter();
        }
        if (!edit) {
            String key = stateKey();
            if (!key.equals(builtState)) {
                buildAll();
            }
        }
    }

    private String stateKey() {
        Contract c = contract();
        UUID id = cc.getContractId();
        return (id == null ? "none" : id + ":" + (c == null ? "?" : c.version + ":" + c.status)) + ":" + edit;
    }

    // ================================================================== building widgets

    private void buildAll() {
        buttonList.clear();
        fields.clear();
        cc.editMode = edit;
        builtState = edit ? "edit" : stateKey();
        if (edit) {
            buildEdit();
        } else {
            buildView();
        }
    }

    private void addButtons(List<int[]> ids, List<String> labels) {
        int n = ids.size();
        if (n == 0) {
            return;
        }
        int gap = 4;
        int w = (W - 16 - gap * (n - 1)) / n;
        for (int i = 0; i < n; i++) {
            buttonList.add(new GuiButton(ids.get(i)[0], guiLeft + 8 + i * (w + gap), guiTop + 148, w, 14, labels.get(i)));
        }
    }

    private void buildView() {
        Contract c = contract();
        if (c == null) {
            return;
        }
        UUID u = me();
        boolean creator = u.equals(c.creatorId);
        boolean customer = c.customer.is(u);
        boolean contractor = c.contractor.is(u);
        boolean party = customer || contractor;
        boolean involved = party || creator;
        ContractStatus s = c.status;

        List<int[]> ids = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        boolean pending = s == ContractStatus.DRAFT || s == ContractStatus.PENDING_SIGNATURE;
        boolean canSign = pending && ((customer && !c.customer.isSigned()) || (contractor && !c.contractor.isSigned())
                || (c.open && !c.contractor.isSet() && !customer));
        if (canSign) {
            add(ids, labels, B_SIGN, "gui.resourcecontracts.btn_sign");
        }
        if (s == ContractStatus.DRAFT && creator) {
            add(ids, labels, B_EDIT, "gui.resourcecontracts.btn_edit");
        }
        if (s == ContractStatus.PENDING_SIGNATURE && creator) {
            add(ids, labels, B_REOPEN, "gui.resourcecontracts.btn_reopen");
        }
        if (pending && involved) {
            add(ids, labels, B_CANCEL, "gui.resourcecontracts.btn_cancel");
        }
        if (s == ContractStatus.ACTIVE && party) {
            add(ids, labels, B_TERMINATE, "gui.resourcecontracts.btn_terminate");
        }
        if (s == ContractStatus.ACTIVE && contractor) {
            add(ids, labels, B_DELIVER, "gui.resourcecontracts.btn_deliver");
        }
        if (s == ContractStatus.ACTIVE && customer && hasReward(c)) {
            add(ids, labels, B_DEPOSIT, "gui.resourcecontracts.btn_deposit");
        }
        if (s.isFinal() && party) {
            add(ids, labels, B_CLAIM, "gui.resourcecontracts.btn_claim");
        }
        addButtons(ids, labels);
    }

    private static void add(List<int[]> ids, List<String> labels, int id, String langKey) {
        ids.add(new int[]{id});
        labels.add(I18n.format(langKey));
    }

    private static boolean hasReward(Contract c) {
        for (Position p : c.positions) {
            if (p.hasReward()) {
                return true;
            }
        }
        return false;
    }

    private GuiTextField tf(int id, int x, int y, int w, String text, int max) {
        GuiTextField f = new GuiTextField(id, fontRenderer, x, y, w, 12);
        f.setMaxStringLength(max);
        f.setText(text == null ? "" : text);
        fields.add(f);
        return f;
    }

    private void buildEdit() {
        int gl = guiLeft;
        int gt = guiTop;
        fTitle = tf(1, gl + 8, gt + 17, 240, mTitle, Reference.MAX_TITLE);
        fCustomer = tf(2, gl + 8, gt + 37, 118, mCustomer, Reference.MAX_NAME);
        fContractor = tf(3, gl + 130, gt + 37, 118, mContractor, Reference.MAX_NAME);
        fHours = tf(4, gl + 8, gt + 57, 50, mHours, 6);
        fPenalty = tf(5, gl + 8, gt + 77, 240, mPenalty, Reference.MAX_TEXT);
        fSpecial = tf(6, gl + 8, gt + 97, 240, mSpecial, Reference.MAX_TEXT);

        buttonList.add(new GuiButton(B_OPEN, gl + 70, gt + 55, 130, 16, openLabel()));
        buttonList.add(new GuiButton(B_SAVE, gl + 8, gt + 111, 56, 14, I18n.format("gui.resourcecontracts.btn_save")));
        buttonList.add(new GuiButton(B_ADD, gl + 68, gt + 111, 56, 14, I18n.format("gui.resourcecontracts.btn_add")));
        buttonList.add(new GuiButton(B_REMOVE, gl + 128, gt + 111, 56, 14, I18n.format("gui.resourcecontracts.btn_remove")));
        buttonList.add(new GuiButton(B_BACK, gl + 188, gt + 111, 60, 14, I18n.format("gui.resourcecontracts.btn_back")));

        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = gt + 138 + i * 16;
            r.button = new GuiButton(B_ROW + i, gl + 8, y, 92, 15, rowLabel(r));
            buttonList.add(r.button);
            r.fAmount = tf(100 + i * 3, gl + 104, y + 2, 40, r.amount, 12);
            r.fRewardItem = tf(101 + i * 3, gl + 148, y + 2, 70, r.rewardItem, 80);
            r.fRewardCount = tf(102 + i * 3, gl + 222, y + 2, 26, r.rewardCount, 6);
        }
    }

    private String openLabel() {
        return I18n.format(mOpen ? "gui.resourcecontracts.open_on" : "gui.resourcecontracts.open_off");
    }

    private String rowLabel(Row r) {
        return fontRenderer.trimStringToWidth(ClientUtil.resourceName(r.key), 84);
    }

    // ================================================================== edit model

    private void enterEdit() {
        Contract c = contract();
        if (c == null) {
            return;
        }
        mTitle = c.title;
        mCustomer = c.customer.name;
        mContractor = c.contractor.name;
        mHours = String.valueOf(c.durationHours);
        mPenalty = c.penalty;
        mSpecial = c.special;
        mOpen = c.open;
        rows.clear();
        for (Position p : c.positions) {
            Row r = new Row();
            r.key = p.key;
            r.amount = String.valueOf(p.required);
            if (p.hasReward()) {
                r.rewardItem = p.rewardItem + (p.rewardMeta != 0 ? "@" + p.rewardMeta : "");
                r.rewardCount = String.valueOf(p.rewardCount);
            }
            rows.add(r);
        }
        if (rows.isEmpty()) {
            rows.add(newRow());
        }
        edit = true;
        buildAll();
    }

    private Row newRow() {
        Row r = new Row();
        List<ClientResources.Info> all = ClientResources.all();
        r.key = all.isEmpty() ? "" : all.get(0).key;
        return r;
    }

    private void capture() {
        if (fTitle == null) {
            return;
        }
        mTitle = fTitle.getText();
        mCustomer = fCustomer.getText();
        mContractor = fContractor.getText();
        mHours = fHours.getText();
        mPenalty = fPenalty.getText();
        mSpecial = fSpecial.getText();
        for (Row r : rows) {
            if (r.fAmount != null) {
                r.amount = r.fAmount.getText();
                r.rewardItem = r.fRewardItem.getText();
                r.rewardCount = r.fRewardCount.getText();
            }
        }
    }

    private void leaveEdit() {
        edit = false;
        fTitle = null;
        rows.clear();
        buildAll();
    }

    private void send() {
        capture();
        UUID id = cc.getContractId();
        if (id == null) {
            return;
        }
        NBTTagCompound t = new NBTTagCompound();
        t.setString("Title", mTitle);
        t.setString("Customer", mCustomer.trim());
        t.setString("Contractor", mContractor.trim());
        t.setBoolean("Open", mOpen);
        t.setInteger("Hours", (int) parse(mHours, 0, Integer.MAX_VALUE));
        t.setString("Penalty", mPenalty);
        t.setString("Special", mSpecial);
        NBTTagList list = new NBTTagList();
        for (Row r : rows) {
            NBTTagCompound p = new NBTTagCompound();
            p.setString("Key", r.key);
            p.setLong("Required", parse(r.amount, 0, Long.MAX_VALUE));
            String item = r.rewardItem.trim();
            if (!item.isEmpty()) {
                int meta = 0;
                int at = item.indexOf('@');
                if (at > 0) {
                    meta = (int) parse(item.substring(at + 1), 0, Integer.MAX_VALUE);
                    item = item.substring(0, at);
                }
                p.setString("RewardItem", item);
                p.setInteger("RewardMeta", meta);
                p.setInteger("RewardCount", (int) parse(r.rewardCount, 0, Integer.MAX_VALUE));
            }
            list.appendTag(p);
        }
        t.setTag("Positions", list);
        PacketHandler.sendToServer(new PacketEditContract(id, t));
    }

    private static long parse(String s, long def, long max) {
        try {
            long v = Long.parseLong(s.trim());
            return Math.max(0, Math.min(v, max));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    // ================================================================== input

    private void act(Action a) {
        UUID id = cc.getContractId();
        if (id != null) {
            PacketHandler.sendToServer(new PacketContractAction(id, a));
        }
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        switch (b.id) {
            case B_SIGN:
                act(Action.SIGN);
                break;
            case B_EDIT:
                enterEdit();
                break;
            case B_REOPEN:
                act(Action.REOPEN);
                break;
            case B_CANCEL:
                act(Action.CANCEL);
                break;
            case B_TERMINATE:
                act(Action.TERMINATE);
                break;
            case B_DELIVER:
                act(Action.DELIVER);
                break;
            case B_DEPOSIT:
                act(Action.DEPOSIT);
                break;
            case B_CLAIM:
                act(Action.CLAIM);
                break;
            case B_SAVE:
                send();
                break;
            case B_BACK:
                leaveEdit();
                break;
            case B_ADD:
                capture();
                if (rows.size() < Reference.MAX_POSITIONS) {
                    rows.add(newRow());
                    buildAll();
                }
                break;
            case B_REMOVE:
                capture();
                if (!rows.isEmpty()) {
                    rows.remove(rows.size() - 1);
                    buildAll();
                }
                break;
            case B_OPEN:
                mOpen = !mOpen;
                b.displayString = openLabel();
                break;
            default:
                if (b.id >= B_ROW && b.id < B_ROW + rows.size()) {
                    Row r = rows.get(b.id - B_ROW);
                    r.key = ClientResources.next(r.key);
                    b.displayString = rowLabel(r);
                }
                break;
        }
    }

    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (edit && code != Keyboard.KEY_ESCAPE) {
            boolean focused = false;
            for (GuiTextField f : fields) {
                if (f.isFocused()) {
                    f.textboxKeyTyped(c, code);
                    focused = true;
                }
            }
            if (focused) {
                return;
            }
        }
        super.keyTyped(c, code);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        super.mouseClicked(x, y, button);
        if (edit) {
            for (GuiTextField f : fields) {
                f.mouseClicked(x, y, button);
            }
        }
    }

    // ================================================================== drawing

    private static int statusColor(ContractStatus s) {
        switch (s) {
            case PENDING_SIGNATURE:
                return 0xB36B00;
            case ACTIVE:
                return 0x007700;
            case COMPLETED:
                return 0x006E8C;
            case BREACHED:
                return 0xAA0000;
            default:
                return 0x555555;
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float pt, int mx, int my) {
        int l = guiLeft;
        int t = guiTop;
        drawRect(l - 1, t - 1, l + xSize + 1, t + ySize + 1, 0xFF000000);
        drawRect(l, t, l + xSize, t + ySize, 0xFFC6C6C6);
        drawRect(l, t, l + xSize, t + 1, 0xFFFFFFFF);
        drawRect(l, t, l + 1, t + ySize, 0xFFFFFFFF);
        drawRect(l, t + ySize - 1, l + xSize, t + ySize, 0xFF555555);
        drawRect(l + xSize - 1, t, l + xSize, t + ySize, 0xFF555555);
        for (Slot s : inventorySlots.inventorySlots) {
            if (s.isEnabled()) {
                drawRect(l + s.xPos - 1, t + s.yPos - 1, l + s.xPos + 17, t + s.yPos + 17, 0xFF373737);
                drawRect(l + s.xPos, t + s.yPos, l + s.xPos + 16, t + s.yPos + 16, 0xFF8B8B8B);
            }
        }
    }

    private void text(String s, int x, int y, int color) {
        fontRenderer.drawString(fontRenderer.trimStringToWidth(s, W - x - 8), x, y, color);
    }

    private String partyLine(String labelKey, Party p, boolean open) {
        String label = I18n.format(labelKey) + ": ";
        if (!p.isSet()) {
            return label + (open ? I18n.format("gui.resourcecontracts.open_slot") : "-");
        }
        return label + p.name + " (" + TextUtil.shortId(p.uuid) + ")  "
                + (p.isSigned() ? I18n.format("gui.resourcecontracts.signed", TextUtil.formatTime(p.signedAt))
                : I18n.format("gui.resourcecontracts.not_signed"));
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mx, int my) {
        if (edit) {
            drawEditLabels();
            return;
        }
        Contract c = contract();
        if (c == null) {
            text(I18n.format(cc.getContractId() == null && cc.hasDesk()
                    ? "gui.resourcecontracts.no_contract" : "gui.resourcecontracts.loading"), 8, 20, 0x404040);
            drawInventoryLabels();
            return;
        }
        String status = I18n.format(c.status.langKey());
        int sw = fontRenderer.getStringWidth(status);
        int tw = (cc.hasDesk() ? 226 : 246) - sw - 8;
        fontRenderer.drawString(fontRenderer.trimStringToWidth(c.displayTitle(), tw), 8, 5, 0x202020);
        fontRenderer.drawString(status, (cc.hasDesk() ? 228 : 248) - sw, 5, statusColor(c.status));

        text(partyLine("gui.resourcecontracts.customer", c.customer, false), 8, 16, 0x202020);
        text(partyLine("gui.resourcecontracts.contractor", c.contractor, c.open), 8, 26, 0x202020);
        text(termLine(c), 8, 36, 0x404040);
        text(I18n.format("gui.resourcecontracts.penalty_line", c.penalty.isEmpty() ? "-" : c.penalty), 8, 46, 0x404040);
        text(I18n.format("gui.resourcecontracts.special_line", c.special.isEmpty() ? "-" : c.special), 8, 56, 0x404040);
        if (c.vaultTotal > 0 || c.escrowTotal > 0) {
            text(I18n.format("gui.resourcecontracts.vault", c.vaultTotal, c.escrowTotal), 8, 66, 0x404040);
        }

        int y = POS_Y;
        for (Position p : c.positions) {
            drawPosition(p, y);
            y += POS_H;
        }
        if (c.positions.isEmpty()) {
            text(I18n.format("gui.resourcecontracts.no_positions"), 8, POS_Y, 0x707070);
        }
        drawInventoryLabels();
    }

    private void drawInventoryLabels() {
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.delivery"), ContainerContract.DELIVERY_X,
                ContainerContract.DELIVERY_Y - 10, 0x404040);
        fontRenderer.drawString(I18n.format("container.inventory"), ContainerContract.INV_X,
                ContainerContract.INV_Y - 10, 0x404040);
    }

    private String termLine(Contract c) {
        if (c.status == ContractStatus.ACTIVE && c.deadline > 0) {
            long left = c.deadline - System.currentTimeMillis();
            return left > 0 ? I18n.format("gui.resourcecontracts.term_left", ClientUtil.duration(left))
                    : I18n.format("gui.resourcecontracts.term_expired");
        }
        if (c.durationHours > 0) {
            return I18n.format("gui.resourcecontracts.term_hours", c.durationHours);
        }
        return I18n.format("gui.resourcecontracts.term_none");
    }

    private void drawPosition(Position p, int y) {
        ItemStack icon = ClientResources.icon(p.key);
        if (!icon.isEmpty()) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(8, y - 1, 0);
            GlStateManager.scale(0.65F, 0.65F, 1F);
            RenderHelper.enableGUIStandardItemLighting();
            itemRender.renderItemAndEffectIntoGUI(icon, 0, 0);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.popMatrix();
        }
        fontRenderer.drawString(fontRenderer.trimStringToWidth(ClientUtil.resourceName(p.key), 92), 22, y,
                p.done() ? 0x007700 : 0x202020);
        int bx = 118;
        int bw = 70;
        drawRect(bx, y + 1, bx + bw, y + 8, 0xFF373737);
        double frac = p.required <= 0 ? 0 : Math.min(1.0, (double) p.collected / p.required);
        drawRect(bx + 1, y + 2, bx + 1 + (int) ((bw - 2) * frac), y + 7, p.done() ? 0xFF2E9E2E : 0xFFD6A21E);
        String count = p.collected + "/" + p.required;
        fontRenderer.drawString(fontRenderer.trimStringToWidth(count, 62), 192, y, 0x202020);
    }

    private void drawEditLabels() {
        int c = 0x404040;
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.f_title"), 8, 8, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.customer"), 8, 28, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.contractor"), 130, 28, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.f_hours"), 8, 48, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.penalty"), 8, 68, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.special"), 8, 88, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.h_resource"), 8, 128, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.h_amount"), 104, 128, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.h_reward"), 148, 128, c);
        fontRenderer.drawString(I18n.format("gui.resourcecontracts.h_qty"), 222, 128, c);
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        super.drawScreen(mx, my, pt);
        if (edit) {
            for (GuiTextField f : fields) {
                f.drawTextBox();
            }
        } else {
            hoverPositions(mx, my);
        }
    }

    private void hoverPositions(int mx, int my) {
        Contract c = contract();
        if (c == null) {
            return;
        }
        int rx = mx - guiLeft;
        int ry = my - guiTop;
        if (rx < 8 || rx > 248 || ry < POS_Y) {
            return;
        }
        int i = (ry - POS_Y) / POS_H;
        if (i < 0 || i >= c.positions.size()) {
            return;
        }
        Position p = c.positions.get(i);
        List<String> tip = new ArrayList<>();
        tip.add(ClientUtil.resourceName(p.key));
        tip.add("\u00a77" + I18n.format("gui.resourcecontracts.kind." + p.kind.name().toLowerCase()));
        tip.add("\u00a77" + p.collected + " / " + p.required);
        if (p.hasReward()) {
            ItemStack r = p.rewardDisplayStack();
            tip.add("\u00a76" + I18n.format("gui.resourcecontracts.reward_tip", p.rewardCount,
                    r.isEmpty() ? p.rewardItem : r.getDisplayName()));
        }
        drawHoveringText(tip, mx, my);
    }
}
