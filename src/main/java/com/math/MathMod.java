package com.math;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * /math          -> uses the XP bottles in your inventory
 * /math <number> -> pretend you have that many bottles
 *
 * Mending: 1 XP = 2 durability. XP bottle = 3-11 XP (avg 7) = ~14 durability.
 */
public class MathMod implements ClientModInitializer {
    private static final double DUR_PER_BOTTLE = 14.0;
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final String[] NAMES = {"Helmet", "Chestplate", "Leggings", "Boots"};

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("math")
                        .executes(ctx -> run(ctx.getSource(), -1))
                        .then(ClientCommandManager.argument("bottles", IntegerArgumentType.integer(0))
                                .executes(ctx -> run(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "bottles"))))));
    }

    private static boolean hasMending(ItemStack stack) {
        return stack.getEnchantments().getEnchantments().stream()
                .anyMatch(e -> e.matchesKey(Enchantments.MENDING));
    }

    private static int run(FabricClientCommandSource src, int override) {
        ClientPlayerEntity p = src.getPlayer();

        int bottles = override;
        if (bottles < 0) {
            bottles = 0;
            for (int i = 0; i < p.getInventory().size(); i++) {
                ItemStack s = p.getInventory().getStack(i);
                if (s.isOf(Items.EXPERIENCE_BOTTLE)) bottles += s.getCount();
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
            src.sendFeedback(Text.literal("§e[Math] No worn armor with Mending needs repairing."));
            return 1;
        }
        if (bottles == 0) {
            src.sendFeedback(Text.literal("§e[Math] You have no XP bottles."));
            return 1;
        }

        int n = idx.size();
        double budget = bottles * DUR_PER_BOTTLE;

        // Find the level L everything gets raised to (capped at each piece's max).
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

        // Round to whole bottles so the total stays correct (largest remainder).
        int total = (int) Math.min(bottles, Math.round(sum));
        int[] give = new int[n];
        int used = 0;
        for (int i = 0; i < n; i++) { give[i] = (int) Math.floor(exact[i]); used += give[i]; }
        while (used < total) {
            int best = -1; double bestFrac = -1;
            for (int i = 0; i < n; i++) {
                double frac = exact[i] - give[i];
                if (frac > bestFrac) { bestFrac = frac; best = i; }
            }
            give[best]++; used++;
        }

        src.sendFeedback(Text.literal("§6[Math] §fYou have §b" + bottles + " §fXP bottles (~14 durability each)"));
        for (int i = 0; i < n; i++) {
            double after = Math.min(max.get(i), dur.get(i) + give[i] * DUR_PER_BOTTLE);
            src.sendFeedback(Text.literal("§7- §f" + NAMES[idx.get(i)] + ": §a" + give[i]
                    + " bottles §7(" + (int) Math.round(dur.get(i)) + " -> ~" + (int) Math.round(after) + ")"));
        }
        src.sendFeedback(Text.literal("§7Tip: wear only one piece at a time and throw its bottles at your feet. Results are averages (bottles give 3-11 XP)."));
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
