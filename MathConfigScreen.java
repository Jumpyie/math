package com.math;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class MathConfigScreen extends Screen {
    private final Screen parent;
    private final int page;

    public MathConfigScreen(Screen parent, int page) {
        super(Text.literal("Math Settings"));
        this.parent = parent;
        this.page = page;
    }

    @Override
    protected void init() {
        int lx = this.width / 2 - 155;
        int rx = this.width / 2 + 5;
        int y0 = 40;
        int dy = 24;

        if (page == 0) {
            toggle(lx, y0, "On-screen display", () -> MathConfig.hudEnabled, v -> MathConfig.hudEnabled = v);
            toggle(rx, y0, "Chat output", () -> MathConfig.chatEnabled, v -> MathConfig.chatEnabled = v);
            cycle(lx, y0 + dy, "Style", new String[]{"Compact", "Detailed"},
                    () -> MathConfig.detailed ? 1 : 0, v -> MathConfig.detailed = v == 1);
            cycle(rx, y0 + dy, "Colour", MathConfig.COLOR_NAMES, () -> MathConfig.colorIndex, v -> MathConfig.colorIndex = v);
            cycle(lx, y0 + dy * 2, "Position", MathConfig.POS_NAMES, () -> MathConfig.posIndex, v -> MathConfig.posIndex = v);
            toggle(rx, y0 + dy * 2, "Bold", () -> MathConfig.bold, v -> MathConfig.bold = v);
            toggle(lx, y0 + dy * 3, "Text shadow", () -> MathConfig.shadow, v -> MathConfig.shadow = v);
            toggle(rx, y0 + dy * 3, "Background box", () -> MathConfig.background, v -> MathConfig.background = v);
        } else {
            addDrawableChild(new Slider(lx, y0, 150, "Text size", 0.5, 8.0, MathConfig.scale, false, v -> MathConfig.scale = v));
            addDrawableChild(new Slider(rx, y0, 150, "Show for (sec)", 1, 300, MathConfig.seconds, true, v -> MathConfig.seconds = (int) v));
            addDrawableChild(new Slider(lx, y0 + dy, 150, "Offset X", -400, 400, MathConfig.offsetX, true, v -> MathConfig.offsetX = (int) v));
            addDrawableChild(new Slider(rx, y0 + dy, 150, "Offset Y", -400, 400, MathConfig.offsetY, true, v -> MathConfig.offsetY = (int) v));
            addDrawableChild(new Slider(lx, y0 + dy * 2, 150, "Bottles per batch", 1, 64, MathConfig.batch, true, v -> MathConfig.batch = (int) v));
            addDrawableChild(ButtonWidget.builder(Text.literal("Reset to defaults"), b -> {
                MathConfig.reset();
                MathConfig.save();
                this.client.setScreen(new MathConfigScreen(parent, page));
            }).dimensions(rx, y0 + dy * 2, 150, 20).build());
        }

        int by = this.height - 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("Preview"), b -> {
            MathConfig.save();
            MathHud.preview();
        }).dimensions(this.width / 2 - 155, by, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(page == 0 ? "Next: Size & Position" : "Back: Display"), b -> {
            MathConfig.save();
            this.client.setScreen(new MathConfigScreen(parent, 1 - page));
        }).dimensions(this.width / 2 - 50, by, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> this.close())
                .dimensions(this.width / 2 + 55, by, 100, 20).build());
    }

    private void toggle(int x, int y, String label, BooleanSupplier get, Consumer<Boolean> set) {
        addDrawableChild(ButtonWidget.builder(onOff(label, get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(onOff(label, get.getAsBoolean()));
            MathConfig.save();
        }).dimensions(x, y, 150, 20).build());
    }

    private void cycle(int x, int y, String label, String[] names, IntSupplier get, IntConsumer set) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + names[get.getAsInt()]), b -> {
            set.accept((get.getAsInt() + 1) % names.length);
            b.setMessage(Text.literal(label + ": " + names[get.getAsInt()]));
            MathConfig.save();
        }).dimensions(x, y, 150, 20).build());
    }

    private static Text onOff(String label, boolean v) {
        return Text.literal(label + ": " + (v ? "ON" : "OFF"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Math Settings - " + (page == 0 ? "Display" : "Size & Position")),
                this.width / 2, 15, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        MathConfig.save();
        this.client.setScreen(parent);
    }

    private static class Slider extends SliderWidget {
        private final String label;
        private final double min;
        private final double max;
        private final boolean whole;
        private final DoubleConsumer set;

        Slider(int x, int y, int w, String label, double min, double max, double cur, boolean whole, DoubleConsumer set) {
            super(x, y, w, 20, Text.empty(), (cur - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.whole = whole;
            this.set = set;
            updateMessage();
        }

        private double current() {
            double v = min + this.value * (max - min);
            return whole ? Math.round(v) : Math.round(v * 10.0) / 10.0;
        }

        @Override
        protected void updateMessage() {
            if (label == null) return;
            double v = current();
            setMessage(Text.literal(label + ": " + (whole ? String.valueOf((long) v) : String.valueOf(v))));
        }

        @Override
        protected void applyValue() {
            set.accept(current());
            MathConfig.save();
        }
    }
}
