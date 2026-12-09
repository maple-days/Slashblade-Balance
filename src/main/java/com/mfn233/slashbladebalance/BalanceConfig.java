package com.mfn233.slashbladebalance;

import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.ability.ArmorPiercing;
import mods.flammpfeil.slashblade.ability.DamageLimitter;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.util.ArrayList;
import java.util.List;

/**
 * 在游戏里读写 SlashBlade 的 difficulty 配置。
 *
 * 平衡调参的痛点是"改 → 存 → 重启 → 试"，一轮五分钟。这里把配置文件直接暴露成命令，
 * 并对四个伤害键做**热生效**（写回静态字段，不用重启）。
 *
 * 语义按配置里的写法：100 表示 1.0 倍，-1 表示不限制。
 */
public final class BalanceConfig {

    private static final String CATEGORY = "difficulty";

    private BalanceConfig() {
    }

    private static Configuration cfg() {
        return SlashBlade.mainConfiguration;
    }

    public static List<String> list() {
        List<String> out = new ArrayList<String>();
        Configuration c = cfg();
        if (c == null) {
            out.add("§cSlashBlade 的配置还没加载");
            return out;
        }
        for (String key : c.getCategoryNames().contains(CATEGORY)
                ? c.getCategory(CATEGORY).keySet() : new java.util.TreeSet<String>()) {
            Property p = c.getCategory(CATEGORY).get(key);
            if (p != null) {
                out.add(String.format("%-28s %s", key, p.getString()));
            }
        }
        if (out.isEmpty()) {
            out.add("§7difficulty 分类里没有可读的键");
        }
        return out;
    }


    /** GUI 用：按字母序返回 key / value（Configuration 的 category 不保留写入顺序） */
    public static List<String[]> entries() {
        List<String[]> out = new ArrayList<String[]>();
        Configuration c = cfg();
        if (c == null) {
            return out;
        }
        if (!c.getCategoryNames().contains(CATEGORY)) {
            return out;
        }
        for (String key : new java.util.TreeSet<String>(c.getCategory(CATEGORY).keySet())) {
            Property p = c.getCategory(CATEGORY).get(key);
            if (p != null) {
                out.add(new String[]{key, p.getString()});
            }
        }
        return out;
    }

    /** 这个键改了能不能立刻生效 */
    public static boolean isLive(String key) {
        return "DamageMultiplier".equals(key) || "DamageLimit".equals(key)
                || "DamageAPMultiplier".equals(key) || "DamageAPLimit".equals(key);
    }

    /** set() 的结果：调用方（命令 / GUI）用它判断成败，不再靠嗅探颜色码 */
    public static final class Result {
        public final boolean ok;
        public final String message;

        private Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }

        static Result ok(String message) {
            return new Result(true, message);
        }

        static Result fail(String message) {
            return new Result(false, message);
        }
    }

    /** 写入一个键；能热生效的顺手推给静态字段 */
    public static Result set(String key, String value) {
        Configuration c = cfg();
        if (c == null) {
            return Result.fail("§cSlashBlade 的配置还没加载");
        }
        Property p = c.getCategory(CATEGORY).get(key);
        if (p == null) {
            return Result.fail("§c没有这个键：" + key);
        }
        String old = p.getString();
        try {
            p.set(value);
            c.save();
        } catch (Exception e) {
            SlashbladeBalance.LOGGER.warn("Failed to write {} = {}", key, value, e);
            return Result.fail("§c" + key + " 写入失败：" + e.getMessage());
        }

        String live = applyLive(key, value);
        return Result.ok("§a" + key + " ： §7" + old + " §f→ §a" + value
                + (live.isEmpty() ? " §8（重启后生效）" : " §8" + live));
    }

    /** 重新从磁盘读一遍，并把可热的键推下去 */
    public static String reload() {
        Configuration c = cfg();
        if (c == null) {
            return "§cSlashBlade 的配置还没加载";
        }
        c.load();
        StringBuilder sb = new StringBuilder();
        for (String key : new String[]{"DamageMultiplier", "DamageAPMultiplier", "DamageLimit", "DamageAPLimit"}) {
            Property p = c.getCategory(CATEGORY).get(key);
            if (p != null) {
                sb.append(applyLive(key, p.getString()));
            }
        }
        return "§a已重新读取配置" + sb;
    }

    /**
     * 把 100 = 1.0 倍的写法换算后写进静态字段。
     * 这几个键是 SlashBlade 内部唯一暴露了 setter 的伤害参数，其余只能等重启。
     */
    private static String applyLive(String key, String value) {
        try {
            float v = Float.parseFloat(value.trim());
            if ("DamageMultiplier".equals(key)) {
                DamageLimitter.setFactor(v / 100f);
                return "（已热生效：DamageLimitter.factor=" + (v / 100f) + "）";
            }
            if ("DamageLimit".equals(key)) {
                DamageLimitter.setLimit(v);
                return "（已热生效：DamageLimitter.limit=" + v + "）";
            }
            if ("DamageAPMultiplier".equals(key)) {
                ArmorPiercing.setFactor(v / 100f);
                return "（已热生效：ArmorPiercing.factor=" + (v / 100f) + "）";
            }
            if ("DamageAPLimit".equals(key)) {
                ArmorPiercing.setLimit(v);
                return "（已热生效：ArmorPiercing.limit=" + v + "）";
            }
        } catch (Throwable t) {
            return "（热生效失败：" + t.getMessage() + "）";
        }
        return "";
    }
}
