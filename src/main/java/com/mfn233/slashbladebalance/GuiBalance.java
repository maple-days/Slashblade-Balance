package com.mfn233.slashbladebalance;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.lwjgl.input.Keyboard;

/**
 * /sbb gui 打开的平衡面板。
 *
 * 结构全部用原版现成控件，不再自己画：
 *   - 列表与滚动条 = {@link GuiListExtended}（继承自 GuiSlot，自带滚轮、轨道、滑块、滚动吸附）
 *   - 每行的输入框   = {@link GuiTextField}（自带光标、选区、剪贴板、输入校验）
 *   - 按钮           = {@link GuiButton}
 *
 * 为什么每行用输入框而不是 GuiSlider：这 8 个键里 DamageLimit / DamageAPLimit 用 -1
 * 表示"不限制"，线性滑条对 -1 这个哨兵值没有意义；输入框对所有键都成立，
 * 也免去了"100 要点 100 下"的问题（旧版用 ±1 按钮 + Shift ×10 也只是缓解）。
 *
 * 每行的控件由 Entry 自己持有并转发鼠标事件，这是原版 GuiOptionsRowList / GuiKeyBindingList
 * 的既有做法（Entry 里放控件，mousePressed/mouseReleased 转发），不是创新。
 */
public class GuiBalance extends GuiScreen {

    private static final int ROW_H = 24;
    private static final int CARD_W = 360;
    private static final int FIELD_W = 72;
    private static final int FIELD_H = 18;

    private static final int ID_SAVE = 1000;
    private static final int ID_RELOAD = 1001;
    private static final int ID_CLOSE = 1002;

    private KeyList list;
    private String status = "";

    @Override
    public void initGui() {
        this.buttonList.clear();

        int cardW = Math.min(CARD_W, this.width - 40);
        int listTop = 52;
        int listBottom = Math.max(listTop + ROW_H * 3, this.height - 70);

        this.list = new KeyList(this.width, this.height, listTop, listBottom, ROW_H, cardW);
        this.list.reload();

        int cx = this.width / 2;
        int footer = this.list.bottom + 8;
        this.buttonList.add(new GuiButton(ID_SAVE, cx - 155, footer, 100, 20, "保存并应用"));
        this.buttonList.add(new GuiButton(ID_RELOAD, cx - 50, footer, 100, 20, "重载"));
        this.buttonList.add(new GuiButton(ID_CLOSE, cx + 55, footer, 100, 20, "关闭"));
    }

    // ---------------------------------------------------------------- 绘制

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();

        // 先画列表：GuiSlot 会用 overlayBackground 覆盖 top 以上 / bottom 以下两个区域，
        // 标题必须画在它之后，否则会被盖掉。
        this.list.drawScreen(mouseX, mouseY, partialTicks);

        this.drawCenteredString(this.fontRenderer, "拔刀剑平衡 §7difficulty", this.width / 2, 22, 0xFFFFFF);
        this.drawCenteredString(this.fontRenderer,
                "§8整数百分比（100 = 1.0 倍）；§a即时§8 的四项立即生效，其余保存后需重启",
                this.width / 2, 36, 0x808A96);

        if (!this.status.isEmpty()) {
            this.drawCenteredString(this.fontRenderer, this.status, this.width / 2, this.list.bottom + 32, 0xA0ACBC);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        for (Entry e : this.list.entries) {
            e.field.updateCursorCounter();
        }
    }

    // ---------------------------------------------------------------- 输入

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        this.list.handleMouseInput();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        boolean consumed = this.list.mouseClicked(mouseX, mouseY, mouseButton);
        if (!consumed) {
            // 点到空白处或按钮：所有输入框失焦
            for (Entry e : this.list.entries) {
                e.field.setFocused(false);
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        this.list.mouseReleased(mouseX, mouseY, state);
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        for (Entry e : this.list.entries) {
            if (e.field.isFocused() && e.field.textboxKeyTyped(typedChar, keyCode)) {
                e.refreshColor();
                return;
            }
        }
        if (keyCode == Keyboard.KEY_RETURN) {
            this.apply();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    // ---------------------------------------------------------------- 动作

    /** 调数值时让世界继续跑（沿用旧面板行为，默认值是 true 会暂停游戏） */
    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case ID_SAVE:
                this.apply();
                break;
            case ID_RELOAD:
                this.status = BalanceConfig.reload();
                this.list.reload();
                break;
            case ID_CLOSE:
                this.mc.displayGuiScreen(null);
                break;
            default:
                break;
        }
    }

    /**
     * 只写回真正改动过的键。
     *
     * 不再切新实例：Entry 不是按钮，重建 entries 不影响 GuiScreen.mouseClicked 正在遍历的
     * buttonList，所以在原地刷新即可 —— 这也是 0.2.0 修掉"反馈丢失"之后的自然演进。
     */
    private void apply() {
        int ok = 0;
        int changed = 0;
        StringBuilder fail = new StringBuilder();

        for (Entry e : this.list.entries) {
            String typed = e.field.getText().trim();
            if (typed.isEmpty() || typed.equals(e.original)) {
                continue;
            }
            changed++;
            BalanceConfig.Result r = BalanceConfig.set(e.key, typed);
            if (r.ok) {
                ok++;
            } else {
                fail.append(' ').append(e.key);
            }
        }

        if (changed == 0) {
            this.status = "§7没有改动";
            return;
        }
        if (fail.length() == 0) {
            this.status = "§a已应用 " + ok + " 项";
        } else {
            this.status = "§c" + ok + " 项已应用，失败：" + fail;
        }
        SlashbladeBalance.LOGGER.info("Balance GUI applied {} of {} changed key(s)", ok, changed);
        this.list.reload();
    }

    // ---------------------------------------------------------------- 列表

    /** 整块列表。滚动、滚动条、点击命中全部由 GuiSlot 负责。 */
    private final class KeyList extends GuiListExtended {

        private final List<Entry> entries = new ArrayList<Entry>();
        private final int cardW;

        KeyList(int width, int height, int top, int bottom, int slotHeight, int cardW) {
            super(GuiBalance.this.mc, width, height, top, bottom, slotHeight);
            this.cardW = cardW;
        }

        void reload() {
            this.entries.clear();
            int i = 0;
            for (String[] e : BalanceConfig.entries()) {
                this.entries.add(new Entry(e[0], e[1], i++));
            }
        }

        @Override
        protected int getSize() {
            return this.entries.size();
        }

        @Override
        public IGuiListEntry getListEntry(int index) {
            return this.entries.get(index);
        }

        @Override
        public int getListWidth() {
            return this.cardW;
        }

        @Override
        protected int getScrollBarX() {
            // 紧贴卡片右缘，GuiSlot 会在 [x, x+6) 画轨道与滑块
            return (this.width + this.cardW) / 2;
        }
    }

    // ---------------------------------------------------------------- 行

    /** 一个键一行：左边键名 + 即时/需重启标记，右边一个原版输入框。 */
    private final class Entry implements GuiListExtended.IGuiListEntry {

        private final String key;
        private final String original;
        private final GuiTextField field;

        Entry(String key, String value, int index) {
            this.key = key;
            this.original = value;
            this.field = new GuiTextField(index, GuiBalance.this.fontRenderer, 0, 0, FIELD_W, FIELD_H);
            this.field.setMaxStringLength(8);
            this.field.setCanLoseFocus(true);
            this.field.setText(value);
            this.refreshColor();
        }

        private void place(int insideLeft, int yPos) {
            this.field.x = insideLeft + GuiBalance.this.list.cardW - FIELD_W - 16;
            this.field.y = yPos + (ROW_H - FIELD_H) / 2;
        }

        @Override
        public void updatePosition(int slotIndex, int x, int y, float partialTicks) {
            this.place(x, y);
        }

        @Override
        public void drawEntry(int slotIndex, int x, int y, int listWidth, int slotHeight,
                              int mouseX, int mouseY, boolean isSelected, float partialTicks) {
            this.place(x, y);

            int labelY = y + (slotHeight - 8) / 2;
            GuiBalance.this.fontRenderer.drawString(this.key, x + 4, labelY, 0xC8D2DE);

            boolean live = BalanceConfig.isLive(this.key);
            String tag = live ? "§a即时" : "§8需重启";
            int tagX = x + 8 + GuiBalance.this.fontRenderer.getStringWidth(this.key);
            GuiBalance.this.fontRenderer.drawString(tag, tagX, labelY, 0x808A96);

            this.field.drawTextBox();
        }

        @Override
        public boolean mousePressed(int slotIndex, int mouseX, int mouseY, int mouseEvent,
                                    int relativeX, int relativeY) {
            boolean hit = this.field.mouseClicked(mouseX, mouseY, mouseEvent);
            if (hit && this.field.isFocused()) {
                for (Entry other : GuiBalance.this.list.entries) {
                    if (other != this) {
                        other.field.setFocused(false);
                    }
                }
            }
            return hit;
        }

        @Override
        public void mouseReleased(int slotIndex, int x, int y, int mouseEvent,
                                  int relativeX, int relativeY) {
            // 输入框不需要释放处理
        }

        /** 能解析成整数就用正常颜色，否则标红 —— 省得点了保存才知道写错 */
        private void refreshColor() {
            this.field.setTextColor(isInt(this.field.getText()) ? 0xE0E0E0 : 0xFF5555);
        }

        private boolean isInt(String s) {
            String t = s == null ? "" : s.trim();
            if (t.isEmpty()) {
                return false;
            }
            try {
                Integer.parseInt(t);
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }
    }
}
