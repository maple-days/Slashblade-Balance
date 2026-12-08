package com.mfn233.slashbladebalance;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 拔刀剑平衡工作台。
 *
 * 两件事：
 *   1. 把包里所有刀的数值导成一张表（攻击力 / 耐久 / SA / 配方），用来判断谁超标
 *   2. 在游戏里直接读写 SlashBlade 的 difficulty 配置，不用反复重启
 *
 * 只做调试，不改任何玩法数值——除非你在命令里明确改。
 */
@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION,
        dependencies = "required-after:flammpfeil.slashblade",
        acceptableRemoteVersions = "*")
public class SlashbladeBalance {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOGGER.info("Slashblade Balance loaded: use /sbb dump to export the blade table");
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // 客户端注册，/sbb gui 才能在多人服务器上也能用
        if (net.minecraftforge.fml.common.FMLCommonHandler.instance().getSide()
                == net.minecraftforge.fml.relauncher.Side.CLIENT) {
            net.minecraftforge.client.ClientCommandHandler.instance
                    .registerCommand(new CommandBladeBalance());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(GuiOpener.class);
            LOGGER.info("Balance GUI tick handler registered");
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandBladeBalance());
    }
}
