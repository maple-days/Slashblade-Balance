package com.mfn233.slashbladebalance;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * /sbb gui 打开的平衡面板。
 *
 * 按钮是**原版 GuiButton**：悬停、按下、点击音效都由原版处理。
 * 滚动是自己做的：每帧把每个按钮的 y 按滚动偏移重算，超出视口的隐藏，
 * 右侧画一条和原版同款的滚动条（黑轨道 + 灰滑块），支持拖动与点轨道跳转。
 *
 * 为什么不用 GuiListExtended：它是"整块列表控件"，会把标题和分隔线一起接管；
 * 而这里只有 8 行、每行要放两个真按钮，手动排布反而更简单可控。
 */
public class GuiBalance extends GuiScreen {

    private static final int ROW_H = 26;
    private static final int BTN_W = 22;
    private static final int BTN_H = 20;
    private static final int BAR_W = 6;

    private final Map<String, String> pending = new LinkedHashMap<String, String>();
    private final List<String[]> entries = new ArrayList<String[]>();

    private String status = "";
    private int panelX, panelY, panelW, panelH;
    private int listTop, listBottom, viewportRows, scrollTop;

    private boolean dragging;
    private int dragStartY, dragStartScroll;
    private int barX, thumbY, thumbH;

    @Override
    public void initGui() {
        this.buttonList.clear();
        this.entries.clear();
        this.entries.addAll(BalanceConfig.entries());

        this.panelW = Math.min(this.width - 40, 440);
        this.viewportRows = Math.max(1, (this.height - 150) / ROW_H);
        this.panelH = 46 + viewportRows * ROW_H + 56;
        this.panelX = (this.width - panelW) / 2;
        this.panelY = (this.height - panelH) / 2;

        this.listTop = panelY + 44;
        this.listBottom = listTop + viewportRows * ROW_H;
        this.barX = panelX + panelW - 10;
        this.scrollTop = Math.max(0, Math.min(scrollTop, maxScroll()));

        for (int i = 0; i < entries.size(); i++) {
            buttonList.add(new GuiButton(i * 2, 0, 0, BTN_W, BTN_H, "-"));
            buttonList.add(new GuiButton(i * 2 + 1, 0, 0, BTN_W, BTN_H, "+"));
        }

        int footer = panelY + panelH - 30;
        buttonList.add(new GuiButton(1000, panelX + 10, footer, 116, 20, "保存并应用"));
        buttonList.add(new GuiButton(1001, panelX + 132, footer, 80, 20, "重载"));
        buttonList.add(new GuiButton(1002, panelX + panelW - 90, footer, 80, 20, "关闭"));

        layoutButtons();
    }

    private int maxScroll() {
        return Math.max(0, entries.size() - viewportRows);
    }

    /** 按滚动偏移重排按钮；视口外的隐藏 */
    private void layoutButtons() {
        for (int i = 0; i < entries.size(); i++) {
            GuiButton minus = buttonList.get(i * 2);
            GuiButton plus = buttonList.get(i * 2 + 1);
            int row = i - scrollTop;
            boolean visible = row >= 0 && row < viewportRows;
            minus.visible = visible;
            plus.visible = visible;
            if (visible) {
                int y = listTop + row * ROW_H;
                minus.x = panelX + panelW - 60;
                minus.y = y;
                plus.x = panelX + panelW - 32;
                plus.y = y;
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();

        drawRect(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xFF000000);
        drawRect(panelX, panelY, panelX + panelW, panelY + panelH, 0xEE101418);

        this.fontRenderer.drawString("§l拔刀剑平衡 §7difficulty", panelX + 10, panelY + 10, 0xFFFFFF);
        drawRect(panelX + 8, panelY + 24, panelX + panelW - 8, panelY + 25, 0xFF3A4A5A);
        this.fontRenderer.drawString("§8Damage* 四个键立即生效；其余写回后需重启",
                panelX + 10, panelY + 30, 0x808A96);

        for (int i = scrollTop; i < Math.min(entries.size(), scrollTop + viewportRows); i++) {
            String key = entries.get(i)[0];
            String value = entries.get(i)[1];
            String shown = pending.containsKey(key) ? pending.get(key) : value;
            boolean dirty = pending.containsKey(key) && !pending.get(key).equals(value);
            int color = dirty ? 0xFFC46B : (BalanceConfig.isLive(key) ? 0x9AE6A0 : 0xC8D2DE);

            int y = listTop + (i - scrollTop) * ROW_H;
            this.fontRenderer.drawString(key, panelX + 12, y + 6, 0xC8D2DE);
            String label = BalanceConfig.isLive(key) ? shown : shown + " §8(需重启)";
            this.fontRenderer.drawString(label, panelX + panelW - 72 - this.fontRenderer.getStringWidth(label),
                    y + 6, color);
        }

        drawScrollBar(mouseX, mouseY);

        if (!status.isEmpty()) {
            this.fontRenderer.drawString(status, panelX + 10, panelY + panelH - 46, 0xA0ACBC);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawScrollBar(int mouseX, int mouseY) {
        int maxScroll = maxScroll();
        if (maxScroll <= 0) {
            dragging = false;
            return;
        }
        int trackH = listBottom - listTop;
        int contentH = entries.size() * ROW_H;
        thumbH = Math.max(20, trackH * viewportRows / Math.max(1, entries.size()));
        thumbH = Math.min(thumbH, trackH - 8);
        int travel = trackH - thumbH;

        if (dragging) {
            int dy = mouseY - dragStartY;
            scrollTop = dragStartScroll + (travel == 0 ? 0 : dy * maxScroll / travel);
            scrollTop = Math.max(0, Math.min(maxScroll, scrollTop));
            layoutButtons();
        }
        thumbY = listTop + (maxScroll == 0 ? 0 : scrollTop * travel / maxScroll);

        drawRect(barX, listTop, barX + BAR_W, listBottom, 0xFF000000);
        drawRect(barX, thumbY, barX + BAR_W, thumbY + thumbH, 0xFF808080);
        drawRect(barX, thumbY, barX + BAR_W - 1, thumbY + thumbH - 1, 0xFFC0C0C0);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int dw = org.lwjgl.input.Mouse.getEventDWheel();
        if (dw != 0 && maxScroll() > 0) {
            scrollTop += dw > 0 ? -1 : 1;
            scrollTop = Math.max(0, Math.min(maxScroll(), scrollTop));
            layoutButtons();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0 && maxScroll() > 0
                && mouseX >= barX && mouseX <= barX + BAR_W
                && mouseY >= listTop && mouseY <= listBottom) {
            if (mouseY >= thumbY && mouseY <= thumbY + thumbH) {
                dragging = true;
                dragStartY = mouseY;
                dragStartScroll = scrollTop;
                return;
            }
            int travel = (listBottom - listTop) - thumbH;
            if (travel > 0) {
                scrollTop = Math.max(0, Math.min(maxScroll(),
                        (mouseY - listTop) * maxScroll() / travel));
                layoutButtons();
            }
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        dragging = false;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id < entries.size() * 2) {
            int index = button.id / 2;
            int dir = (button.id % 2 == 0) ? -1 : 1;
            String key = entries.get(index)[0];
            String cur = pending.containsKey(key) ? pending.get(key) : entries.get(index)[1];
            try {
                int v = Integer.parseInt(cur.trim()) + dir;
                pending.put(key, String.valueOf(v));
                status = "§7已修改 " + key + "，点「保存并应用」写回";
            } catch (NumberFormatException e) {
                status = "§c" + key + " 不是整数";
            }
            return;
        }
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
                SlashbladeBalance.LOGGER.info("Balance GUI applied {} key(s)", ok);
                this.mc.displayGuiScreen(new GuiBalance());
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
}
