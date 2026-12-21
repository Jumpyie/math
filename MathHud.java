package com.math;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

/** Draws the big on-screen plan. Size, colour, position come from MathConfig. */
public class MathHud {
    private static List<String> lines = new ArrayList<>();
    private static long until = 0;

    public static void register() {
        HudElementRegistry.addLast(Identifier.of("math", "plan"), MathHud::render);
    }

    public static void show(List<String> l) {
        lines = new ArrayList<>(l);
        until = System.currentTimeMillis() + MathConfig.seconds * 1000L;
    }

    public static void preview() {
        List<String> l = new ArrayList<>();
        if (MathConfig.detailed) {
            l.add("HELMET: 20 bottles");
            l.add("CHESTPLATE: 1 bottles");
            l.add("LEGGINGS: 18 bottles");
            l.add("BOOTS: 25 bottles");
        } else {
            l.add("H20 C1 L18 B25");
        }
        l.add("Left: 0");
        show(l);
    }

    private static void render(DrawContext ctx, RenderTickCounter tick) {
        if (!MathConfig.hudEnabled || lines.isEmpty() || System.currentTimeMillis() > until) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        float s = (float) MathConfig.scale;
        int pad = 4;
        int lineH = 10;

        List<Text> texts = new ArrayList<>();
        int w = 0;
        for (String l : lines) {
            MutableText t = Text.literal(l);
            if (MathConfig.bold) t = t.formatted(Formatting.BOLD);
            texts.add(t);
            w = Math.max(w, tr.getWidth(t));
        }
        int boxW = w + pad * 2;
        int boxH = lines.size() * lineH + pad * 2;
        float pxW = boxW * s;
        float pxH = boxH * s;

        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        int margin = 6;
        int col = MathConfig.posIndex % 3;
        int row = MathConfig.posIndex / 3;
        float x = col == 0 ? margin : (col == 1 ? (sw - pxW) / 2f : sw - pxW - margin);
        float y = row == 0 ? margin : (row == 1 ? (sh - pxH) / 2f : sh - pxH - margin);
        x += MathConfig.offsetX;
        y += MathConfig.offsetY;

        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(s, s);
        if (MathConfig.background) {
            ctx.fill(0, 0, boxW, boxH, 0x90000000);
        }
        int color = MathConfig.COLORS[MathConfig.colorIndex];
        for (int i = 0; i < texts.size(); i++) {
            ctx.drawText(tr, texts.get(i), pad, pad + i * lineH, color, MathConfig.shadow);
        }
        m.popMatrix();
    }
}
