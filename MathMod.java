package com.math;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * /math               -> plan using the XP bottles in your inventory
 * /math <number>      -> pretend you have that many bottles
 * /math time <sec>    -> how long the on-screen text stays
 * /math config        -> open the settings menu
 *
 * Mending: 1 XP = 2 durability. XP bottle = 3-11 XP (avg 7) = ~14 durability.
 */
public class MathMod implements ClientModInitializer {
    private static final double DUR_PER_BOTTLE = 14.0;
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final String[] NAMES = {"HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"};
    private static final String[] SHORT = {"H", "C", "L", "B"};

    @Override
    public void onInitializeClient() {
        MathConfig.load();
        MathHud.register();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("math")
                        .executes(ctx -> run(ctx.getSource(), -1))
                        .then(ClientCommandManager.literal("config")
                                .executes(ctx -> {
                                    MinecraftClient mc = MinecraftClient.getInstance();
                                    mc.send(() -> mc.setScreen(new MathConfigScreen(null, 0)));
                                    return 1;
                                }))
                        .then(ClientCommandManager.literal("time")
                                .then(ClientCommandManager.argument("seconds", IntegerArgumentType.integer(1, 600))
                                        .executes(ctx -> {
                                            MathConfig.seconds = IntegerArgumentType.getInteger(ctx, "seconds");
                                            MathConfig.save();
                                            say(ctx.getSource(), "§l§a[MATH] On-screen text will stay " + MathConfig.seconds + " seconds.");
                                            return 1;
                                        })))
                        .then(ClientCommandManager.argument("bottles", IntegerArgumentType.integer(0))
                                .executes(ctx -> run(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "bottles"))))));
    }

    private static boolean hasMending(ItemStack stack) {
        return stack.getEnchantments().getEnchantments().stream()
                .anyMatch(e -> e.matchesKey(Enchantments.MENDING));
    }

    private static void say(FabricClientCommandSource src, String s) {
        src.sendFeedback(Text.literal(s));
    }

    private static void chat(FabricClientCommandSource src, String s) {
        if (MathConfig.chatEnabled) say(src, s);
    }

    private static int run(FabricClientCommandSource src, int override) {
        ClientPlayerEntity p = src.getPlayer();

        int total = override;
        if (total < 0) {
            total = 0;
            for (int i = 0; i < p.getInventory().size(); i++) {
                ItemStack s = p.getInventory().getStack(i);
                if (s.isOf(Items.EXPERIENCE_BOTTLE)) total += s.getCount();
            }
        }

        List<Integer> idx = new ArrayList<>();
        List<Double> dur = new ArrayList<>();
        List<Double> max = new ArrayList<>();
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack s = p.getEquippedStack(SLOTS[i]);
            if (s.isEmpty() || !s.isDamageable() || !hasMending(s) || s.getDamage() == 0) continue;
            idx.add(i);
            dur.add((double) (s.getMaxDamage() - s.getDamage()));
            max.add((double) s.getMaxDamage());
        }

        if (idx.isEmpty()) {
            say(src, "§l§a[MATH] Nothing to repair: no damaged Mending armor worn.");
            return 1;
        }
        if (total == 0) {
            say(src, "§l§c[MATH] You have no XP bottles.");
            return 1;
        }

        int n = idx.size();
        double missing = 0;
        for (int i = 0; i < n; i++) missing += max.get(i) - dur.get(i);
        int needFull = (int) Math.ceil(missing / DUR_PER_BOTTLE);

        int batch = Math.min(total, MathConfig.batch);
        double budget = batch * DUR_PER_BOTTLE;

        // Water-fill: raise the lowest pieces first until the batch runs out.
        double top = 0;
        for (double m : max) top = Math.max(top, m);
        double level;
        if (need(dur, max, top) <= budget) {
            level = top;
        } else {
            double lo = 0, hi = top;
            for (int k = 0; k < 60; k++) {
                double mid = (lo + hi) / 2;
                if (need(dur, max, mid) > budget) hi = mid; else lo = mid;
            }
            level = lo;
        }

        double[] exact = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double target = Math.max(dur.get(i), Math.min(level, max.get(i)));
            exact[i] = (target - dur.get(i)) / DUR_PER_BOTTLE;
            sum += exact[i];
        }

        int toUse = (int) Math.min(batch, Math.round(sum));
        int[] give = new int[n];
        int used = 0;
        for (int i = 0; i < n; i++) { give[i] = (int) Math.floor(exact[i]); used += give[i]; }
        while (used < toUse) {
            int best = -1; double bestFrac = -1;
            for (int i = 0; i < n; i++) {
                double frac = exact[i] - give[i];
                if (frac > bestFrac) { bestFrac = frac; best = i; }
            }
            give[best]++; used++;
        }

        int left = total - used;

        // ---- Chat (bold, bright) ----
        chat(src, "§l§6========== [MATH] ==========");
        chat(src, "§l§fBottles: §b" + total + " §f| Full repair needs: §b" + needFull
                + " §f| Missing dura: §b" + (int) Math.round(missing));
        if (total >= needFull) {
            chat(src, "§l§aYOU HAVE ENOUGH FOR A FULL REPAIR! Spare: " + (total - needFull));
        } else {
            chat(src, "§l§eShort by " + (needFull - total) + " bottles for a full repair");
        }
        chat(src, "§l§d>>> THROW NOW (one piece at a time):");

        // ---- On-screen text ----
        List<String> hud = new ArrayList<>();
        StringBuilder compact = new StringBuilder();
        for (int i = 0; i < n; i++) {
            double after = Math.min(max.get(i), dur.get(i) + give[i] * DUR_PER_BOTTLE);
            chat(src, "§l§a" + NAMES[idx.get(i)] + ": §e" + give[i] + " BOTTLES §7("
                    + (int) Math.round(dur.get(i)) + " -> ~" + (int) Math.round(after) + ")");
            if (MathConfig.detailed) {
                hud.add(NAMES[idx.get(i)] + ": " + give[i] + " bottles");
            } else if (give[i] > 0) {
                if (compact.length() > 0) compact.append("  ");
                compact.append(SHORT[idx.get(i)]).append(give[i]);
            }
        }
        if (!MathConfig.detailed) hud.add(compact.length() == 0 ? "DONE" : compact.toString());
        hud.add("Left: " + left);
        MathHud.show(hud);

        chat(src, "§l§fUsed this run: §b" + used + " §f| Left after: §b" + left
                + (left > 0 ? " §f-> run §6/math §fagain after throwing" : ""));
        chat(src, "§l§6==============================");
        return 1;
    }

    private static double need(List<Double> dur, List<Double> max, double level) {
        double t = 0;
        for (int i = 0; i < dur.size(); i++) {
            t += Math.max(0, Math.min(level, max.get(i)) - dur.get(i));
        }
        return t;
    }
}
