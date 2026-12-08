package com.mfn233.slashbladebalance;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiScreen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * /sbb gui 打开的平衡面板。
 *
 * 滚动交给原版的 {@link GuiListExtended}：它自己处理滚轮、滚动条、裁剪和条目高度，
 * 比自己算偏移量可靠得多（第一版就是自己算，结果行一多就溢出屏幕）。
 *
 * 交互仍然保守：改了先挂着，点「保存并应用」才写回配置。
 */
public class GuiBalance extends GuiScreen {

    private static final int SLOT_H = 24;

    private final Map<String, String> pending = new LinkedHashMap<String, String>();
    private List<String[]> entries = new ArrayList<String[]>();
    private BalanceList list;
    private String status = "";

    private int panelX, panelW, listTop, listBottom;

    @Override
    public void initGui() {
        this.buttonList.clear();
        this.entries = BalanceConfig.entries();

        this.panelW = Math.min(this.width - 40, 460);
        this.panelX = (this.width - panelW) / 2;
        this.listTop = 58;
        this.listBottom = this.height - 74;

        this.list = new BalanceList(this.mc, this.width, this.height, listTop, listBottom, SLOT_H);

        int footer = this.height - 46;
        buttonList.add(new GuiButton(1000, panelX + 10, footer, 110, 20, "保存并应用"));
        buttonList.add(new GuiButton(1001, panelX + 126, footer, 80, 20, "重载"));
        buttonList.add(new GuiButton(1002, panelX + panelW - 90, footer, 80, 20, "关闭"));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();

        drawRect(panelX - 1, 30, panelX + panelW + 1, this.height - 54, 0xFF000000);
        drawRect(panelX, 31, panelX + panelW, this.height - 55, 0xEE101418);

        this.fontRenderer.drawString("§l拔刀剑平衡 §7difficulty", panelX + 10, 34, 0xFFFFFF);
        drawRect(panelX + 8, 44, panelX + panelW - 8, 45, 0xFF3A4A5A);

        this.list.drawScreen(mouseX, mouseY, partialTicks);

        if (!status.isEmpty()) {
            this.fontRenderer.drawString(status, panelX + 10, this.height - 62, 0xA0ACBC);
        }
        String hint = "§8Damage* 四个键立即生效；其余写回配置后需重启";
        this.fontRenderer.drawString(hint, panelX + 10, 46, 0x808A96);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        this.list.handleMouseInput();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws java.io.IOException {
        if (this.list.mouseClicked(mouseX, mouseY, mouseButton)) {
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (this.list.mouseReleased(mouseX, mouseY, state)) {
            return;
        }
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case 1000: {
                int ok = 0;
                StringBuilder fail = new StringBuilder();
                for (Map.Entry<String, String> e : pending.entrySet()) {
                    String msg = BalanceConfig.set(e.getKey(), e.getValue());
                    if (msg != null && msg.startsWith("§c")) {
                        fail.append(" ").append(e.getKey());
                    } else {
                        ok++;
                    }
                }
                pending.clear();
                this.mc.displayGuiScreen(new GuiBalance());
                GuiBalance.this.status = "§a已应用 " + ok + " 项"
                        + (fail.length() > 0 ? "§c 失败:" + fail : "");
                break;
            }
            case 1001:
                this.status = BalanceConfig.reload();
                this.mc.displayGuiScreen(new GuiBalance());
                break;
            case 1002:
                this.mc.displayGuiScreen(null);
                break;
            default:
                break;
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /** 原版滚动列表：一个键一行，行内自带 +/- 命中区 */
    private class BalanceList extends GuiListExtended {

        private final java.util.List<Entry> rows = new ArrayList<Entry>();

        BalanceList(Minecraft mc, int width, int height, int top, int bottom, int slotHeight) {
            super(mc, width, height, top, bottom, slotHeight);
            for (String[] e : entries) {
                rows.add(new Entry(e[0], e[1], BalanceConfig.isLive(e[0])));
            }
        }

        @Override
        public Entry getListEntry(int index) {
            return rows.get(index);
        }

        @Override
        protected int getSize() {
            return rows.size();
        }

        @Override
        protected int getScrollBarX() {
            return panelX + panelW - 8;
        }

        private class Entry implements IGuiListEntry {
            private final String key;
            private final String value;
            private final boolean live;

            private int minusX, plusX, btnY;

            Entry(String key, String value, boolean live) {
                this.key = key;
                this.value = value;
                this.live = live;
            }

            @Override
            public void drawEntry(int slotIndex, int x, int y, int listWidth, int slotHeight,
                                  int mouseX, int mouseY, boolean isSelected, float partialTicks) {
                String shown = pending.containsKey(key) ? pending.get(key) : value;
                boolean dirty = pending.containsKey(key) && !pending.get(key).equals(value);
                int color = dirty ? 0xFFC46B : (live ? 0x9AE6A0 : 0xC8D2DE);

                fontRenderer.drawString(key, x + 4, y + 6, 0xC8D2DE);

                String label = live ? shown : shown + " §8(需重启)";
                int valueRight = panelX + panelW - 76;
                fontRenderer.drawString(label, valueRight - fontRenderer.getStringWidth(label), y + 6, color);

                // 两个小按钮，坐标记下来给 mousePressed 用
                minusX = panelX + panelW - 62;
                plusX = panelX + panelW - 34;
                btnY = y + 3;

                drawRect(minusX, btnY, minusX + 22, btnY + 18, 0xFF26303C);
                drawRect(plusX, btnY, plusX + 22, btnY + 18, 0xFF26303C);
                fontRenderer.drawString("-", minusX + 8, btnY + 5, 0xCFE0FF);
                fontRenderer.drawString("+", plusX + 8, btnY + 5, 0xCFE0FF);
            }

            @Override
            public boolean mousePressed(int slotIndex, int mouseX, int mouseY, int mouseEvent,
                                        int relativeX, int relativeY) {
                if (mouseY < btnY || mouseY > btnY + 18) {
                    return false;
                }
                int dir = 0;
                if (mouseX >= minusX && mouseX <= minusX + 22) {
                    dir = -1;
                } else if (mouseX >= plusX && mouseX <= plusX + 22) {
                    dir = 1;
                }
                if (dir == 0) {
                    return false;
                }
                String cur = pending.containsKey(key) ? pending.get(key) : value;
                try {
                    int v = Integer.parseInt(cur.trim()) + dir;
                    pending.put(key, String.valueOf(v));
                    GuiBalance.this.status = "§7已修改 " + key + "，点「保存并应用」写回";
                } catch (NumberFormatException e) {
                    GuiBalance.this.status = "§c" + key + " 不是整数，无法用按钮调整";
                }
                return true;
            }

            @Override
            public void mouseReleased(int slotIndex, int x, int y, int mouseEvent,
                                      int relativeX, int relativeY) {
            }

            @Override
            public void updatePosition(int slotIndex, int x, int y, float partialTicks) {
            }
        }
    }
}
