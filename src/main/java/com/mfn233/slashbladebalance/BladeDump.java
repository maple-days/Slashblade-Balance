package com.mfn233.slashbladebalance;

import mods.flammpfeil.slashblade.ItemSlashBladeNamed;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.io.File;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 把所有刀的数值导出成 TSV，专供平衡判断。
 *
 * 列：display | item | meta | model | texture | baseAttack | maxDamage |
 *     soul | kill | saId | saClass | hasRecipe | recipeClass
 *
 * 有了 baseAttack，才谈得上"哪把刀贵得不合理"。
 * 没有这张表时，任何"这把刀太强"的判断都只是手感。
 */
public final class BladeDump {

    /** 与 BladeIcons 一致：这些不是刀 */
    private static final String[] NOT_BLADES = {
            "proudsoul", "fpn_core", "ofuda", "fluorite",
            "sphere", "ingot", "crystal", "bladesoul"
    };

    private BladeDump() {
    }

    public static boolean isBladeItem(Item item) {
        if (item == null) {
            return false;
        }
        ResourceLocation name = item.getRegistryName();
        if (name == null) {
            return false;
        }
        String path = name.getPath().toLowerCase();
        for (String bad : NOT_BLADES) {
            if (path.contains(bad)) {
                return false;
            }
        }
        if (name.toString().toLowerCase().contains("slashblade")) {
            return true;
        }
        Class<?> c = item.getClass();
        while (c != null && c != Object.class) {
            if (c.getName().toLowerCase().contains("slashblade")) {
                return true;
            }
            c = c.getSuperclass();
        }
        return false;
    }

    /**
     * 导出目录。
     *
     * 用 Forge 的 Loader.getConfigDir()（= <gameDir>/config），服务端与客户端都可用。
     * 原先用 Minecraft.getMinecraft().gameDir 是客户端专属类，专用服务器上执行
     * /sbb dump 会抛 NoClassDefFoundError（Error，命令外层的 catch (Exception) 接不住）。
     */
    public static File file() {
        File dir = new File(net.minecraftforge.fml.common.Loader.instance().getConfigDir(),
                "slashbladebalance");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return new File(dir, "blades.tsv");
    }

    /**
     * 产物签名 → 配方类名（可能多个）。
     *
     * 必须收集全部类名：同一个产物常有多条配方（觉醒 / 升级 / 自定义），
     * 早先的实现用 containsKey 只留第一个，导致 recipeClass 列严重失真
     * （实测 226 行里 RecipeAwakeBlade 独占 73 条，RecipeUpgradeBlade 一条都没有）。
     */
    private static Map<String, List<String>> recipeIndex() {
        Map<String, List<String>> index = new HashMap<String, List<String>>();
        for (IRecipe recipe : ForgeRegistries.RECIPES) {
            ItemStack out;
            try {
                out = recipe.getRecipeOutput();
            } catch (Throwable t) {
                continue;
            }
            if (out == null || out.isEmpty() || !isBladeItem(out.getItem())) {
                continue;
            }
            String sig = signature(out);
            String cls = recipe.getClass().getSimpleName();
            List<String> classes = index.get(sig);
            if (classes == null) {
                classes = new ArrayList<String>();
                index.put(sig, classes);
            }
            if (!classes.contains(cls)) {
                classes.add(cls);
            }
        }
        return index;
    }

    private static String signature(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return stack.getItem().getRegistryName() + "|" + stack.getMetadata();
        }
        return stack.getItem().getRegistryName() + "|" + stack.getMetadata()
                + "|" + ItemSlashBlade.ModelName.get(tag)
                + "|" + ItemSlashBlade.TextureName.get(tag)
                + "|" + ItemSlashBladeNamed.CurrentItemName.get(tag);
    }

    private static List<ItemStack> collect() {
        NonNullList<ItemStack> all = NonNullList.create();
        for (Item item : ForgeRegistries.ITEMS) {
            if (!isBladeItem(item)) {
                continue;
            }
            try {
                item.getSubItems(CreativeTabs.SEARCH, all);
            } catch (Throwable ignored) {
            }
        }
        return new ArrayList<ItemStack>(all);
    }

    /** 导出一张表，返回行数 */
    public static int dump() throws Exception {
        List<ItemStack> blades = collect();
        Map<String, List<String>> recipes = recipeIndex();
        Set<String> seen = new HashSet<String>();
        int n = 0;
        try (PrintWriter w = new PrintWriter(file(), "UTF-8")) {
            w.println("display\titem\tmeta\tmodel\ttexture\tbaseAttack\tmaxDamage\tsoul\tkill\tsaId\tsaClass\thasRecipe\trecipeClass");
            for (ItemStack stack : blades) {
                NBTTagCompound tag = ItemSlashBlade.getItemTagCompound(stack);
                String display = tag == null ? "" : ItemSlashBladeNamed.CurrentItemName.get(tag);
                String model = tag == null ? "" : ItemSlashBlade.ModelName.get(tag);
                String texture = tag == null ? "" : ItemSlashBlade.TextureName.get(tag);
                float base = tag == null ? 0f : ItemSlashBlade.BaseAttackModifier.get(tag);
                int saId = tag == null ? 0 : ItemSlashBlade.SpecialAttackType.get(tag);
                int soul = tag == null ? 0 : ItemSlashBlade.ProudSoul.get(tag);
                int kill = tag == null ? 0 : ItemSlashBlade.KillCount.get(tag);

                String key = signature(stack);
                if (!seen.add(key)) {
                    continue;
                }
                List<String> classes = recipes.get(key);
                String item = stack.getItem().getRegistryName() == null ? "?"
                        : stack.getItem().getRegistryName().toString();
                w.println(String.join("\t",
                        display, item, String.valueOf(stack.getMetadata()), model, texture,
                        String.format("%.2f", base), String.valueOf(stack.getMaxDamage()),
                        String.valueOf(soul), String.valueOf(kill),
                        String.valueOf(saId), saClass(saId),
                        classes == null ? "N" : "Y",
                        classes == null ? "" : String.join("|", classes)));
                n++;
            }
        }
        return n;
    }

    private static String saClass(int id) {
        try {
            Object sa = ItemSlashBlade.specialAttacks.get(id);
            return sa == null ? "" : sa.getClass().getSimpleName();
        } catch (Throwable t) {
            return "";
        }
    }

    /** 按攻击力排前 n 把，供命令直接输出 */
    public static List<String> topLines(int n) throws Exception {
        List<Row> rows = new ArrayList<Row>();
        for (ItemStack stack : collect()) {
            NBTTagCompound tag = ItemSlashBlade.getItemTagCompound(stack);
            if (tag == null) {
                continue;
            }
            String display = ItemSlashBladeNamed.CurrentItemName.get(tag);
            if (display == null || display.isEmpty()) {
                continue;
            }
            rows.add(new Row(display, ItemSlashBlade.BaseAttackModifier.get(tag),
                    stack.getMaxDamage(), saClass(ItemSlashBlade.SpecialAttackType.get(tag))));
        }
        rows.sort((a, b) -> Float.compare(b.attack, a.attack));
        List<String> out = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        for (Row r : rows) {
            if (!seen.add(r.display)) {
                continue;
            }
            out.add(String.format("%-46s %.1f  %d  %s", shortName(r.display), r.attack, r.dur, r.sa));
            if (out.size() >= n) {
                break;
            }
        }
        return out;
    }

    private static String shortName(String key) {
        int i = key.lastIndexOf('.');
        return i >= 0 ? key.substring(i + 1) : key;
    }

    private static final class Row {
        final String display;
        final float attack;
        final int dur;
        final String sa;

        Row(String display, float attack, int dur, String sa) {
            this.display = display;
            this.attack = attack;
            this.dur = dur;
            this.sa = sa;
        }
    }
}
