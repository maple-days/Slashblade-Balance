package com.mfn233.slashbladebalance;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;

import java.util.Collections;
import java.util.List;

/**
 * /sbb —— 平衡工作台的全部入口。
 *
 *   /sbb dump            导出 blades.tsv（攻击力 / 耐久 / SA / 配方）
 *   /sbb top [n]         聊天里列出攻击力最高的 n 把刀
 *   /sbb cfg list        列出 difficulty 分类的配置
 *   /sbb cfg set k v     改一个键（伤害相关会热生效）
 *   /sbb cfg reload      重新读配置
 */
public class CommandBladeBalance extends CommandBase {

    @Override
    public String getName() {
        return "sbb";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/sbb <dump|top|cfg>";
    }

    /**
     * 2 = 需要 OP。命令会写服务端磁盘（dump）和改服端难度配置（cfg set），
     * 不能对普通玩家开放；单人/整合包内由 OP 自己使用，没有实际损失。
     */
    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                          String[] args, net.minecraft.util.math.BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "dump", "top", "gui", "cfg");
        }
        if (args.length == 2 && "cfg".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "list", "set", "reload");
        }
        if (args.length == 3 && "cfg".equalsIgnoreCase(args[0]) && "set".equalsIgnoreCase(args[1])) {
            List<String> keys = new java.util.ArrayList<String>();
            for (String[] e : BalanceConfig.entries()) {
                keys.add(e[0]);
            }
            return getListOfStringsMatchingLastWord(args, keys.toArray(new String[0]));
        }
        return Collections.emptyList();
    }

    @Override
    public List<String> getAliases() {
        return Collections.singletonList("slashbladebalance");
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) {
            msg(sender, "§6/sbb dump §7— 导出 blades.tsv");
            msg(sender, "§6/sbb gui §7— 打开平衡面板");
            msg(sender, "§6/sbb top [n] §7— 攻击力前 n 名");
            msg(sender, "§6/sbb cfg list|set|reload §7— 调 difficulty 配置");
            return;
        }
        try {
            switch (args[0].toLowerCase()) {
                case "dump": {
                    int n = BladeDump.dump();
                    msg(sender, "§a已导出 §f" + n + " §a把刀 → §7" + BladeDump.file().getAbsolutePath());
                    break;
                }
                case "gui": {
                    try {
                        GuiOpener.request();          // 客户端才有的类，服务端会抛异常
                    } catch (Throwable t) {
                        msg(sender, "§c/sbb gui 打不开：" + t.getClass().getSimpleName() + " " + t.getMessage());
                    }
                    break;
                }
                case "top": {
                    int n = args.length > 1 ? parseInt(args[1], 5, 200) : 15;
                    List<String> rows = BladeDump.topLines(n);
                    msg(sender, "§6攻击力前 " + rows.size() + " 名（攻击力 / 耐久 / SA）");
                    for (String r : rows) {
                        msg(sender, "§7" + r);
                    }
                    break;
                }
                case "cfg": {
                    if (args.length < 2) {
                        msg(sender, "§c用法：/sbb cfg <list|set|reload>");
                        return;
                    }
                    switch (args[1].toLowerCase()) {
                        case "list": {
                            for (String line : BalanceConfig.list()) {
                                msg(sender, "§7" + line);
                            }
                            break;
                        }
                        case "set": {
                            if (args.length < 4) {
                                msg(sender, "§c用法：/sbb cfg set <键> <值>");
                                return;
                            }
                            msg(sender, BalanceConfig.set(args[2], args[3]).message);
                            break;
                        }
                        case "reload":
                            msg(sender, BalanceConfig.reload());
                            break;
                        default:
                            msg(sender, "§c未知子命令：" + args[1]);
                            break;
                    }
                    break;
                }
                default:
                    msg(sender, "§c未知子命令：" + args[0]);
                    break;
            }
        } catch (Exception e) {
            SlashbladeBalance.LOGGER.error("/sbb failed", e);
            msg(sender, "§c执行失败：" + e);
        }
    }

    private static void msg(ICommandSender sender, String text) {
        sender.sendMessage(new TextComponentString(text));
    }
}
