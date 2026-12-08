package com.mfn233.slashbladebalance;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * 打开平衡面板的排队点。
 *
 * 直接 displayGuiScreen 有两个坑：
 *   1. 命令从聊天栏执行，聊天界面关闭会把刚打开的 GUI 顶掉
 *   2. 主菜单阶段 mc.world 为 null，有的 mod 会在 GuiOpen 事件里去读世界时间而抛 NPE
 *
 * 所以这里只置一个标志，由客户端 tick 在下一帧消费：那时聊天栏已关、事件也走完了。
 */
public final class GuiOpener {

    private static boolean pending;

    private GuiOpener() {
    }

    public static void request() {
        pending = true;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !pending) {
            return;
        }
        pending = false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null && mc.currentScreen != null) {
            // 还在主菜单也行，GuiBalance 不依赖世界
        }
        mc.displayGuiScreen(new GuiBalance());
        SlashbladeBalance.LOGGER.info("Balance GUI opened");
    }
}
