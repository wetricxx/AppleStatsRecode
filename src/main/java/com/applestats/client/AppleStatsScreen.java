package com.applestats.client;

import com.applestats.config.AppleStatsConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class AppleStatsScreen extends Screen {
    private final Screen parent;
    private final AppleStatsConfig config;

    public AppleStatsScreen(Screen parent) {
        super(Component.literal("APPLESTATS \u2014 \u041D\u0430\u0441\u0442\u0440\u043E\u0439\u043A\u0438"));
        this.parent = parent;
        this.config = AppleStatsClient.CONFIG;
    }

    @Override
    protected void init() {
        int leftX = this.width / 2 - 205;
        int rightX = this.width / 2 + 5;
        int colWidth = 200;
        int startY = 44;
        int stepY = 23;

        addToggleButton(leftX, startY, colWidth, "\uD83C\uDF4E \u0417\u043E\u043B\u043E\u0442\u044B\u0435 \u044F\u0431\u043B\u043E\u043A\u0438",
                () -> config.trackGoldenApples, v -> config.trackGoldenApples = v);
        addToggleButton(leftX, startY + stepY, colWidth, "\u2728 \u0417\u0430\u0447\u0430\u0440\u043E\u0432\u0430\u043D\u043D\u044B\u0435 \u044F\u0431\u043B\u043E\u043A\u0438",
                () -> config.trackEnchantedApples, v -> config.trackEnchantedApples = v);
        addToggleButton(leftX, startY + stepY * 2, colWidth, "\uD83D\uDD78 \u041F\u0430\u0443\u0442\u0438\u043D\u0430",
                () -> config.trackCobweb, v -> config.trackCobweb = v);
        addToggleButton(leftX, startY + stepY * 3, colWidth, "\uD83D\uDCA7 \u0412\u043E\u0434\u0430",
                () -> config.trackWater, v -> config.trackWater = v);
        addToggleButton(leftX, startY + stepY * 4, colWidth, "\uD83D\uDD25 \u041B\u0430\u0432\u0430",
                () -> config.trackLava, v -> config.trackLava = v);
        addToggleButton(leftX, startY + stepY * 5, colWidth, "\uD83E\uDDEA \u0417\u0435\u043B\u044C\u044F",
                () -> config.trackPotions, v -> config.trackPotions = v);
        addToggleButton(leftX, startY + stepY * 6, colWidth, "\u2620 \u0422\u043E\u0442\u0435\u043C\u044B",
                () -> config.trackTotems, v -> config.trackTotems = v);

        this.addRenderableWidget(Button.builder(
                Component.literal("\u0426\u0432\u0435\u0442 \u0442\u0435\u043A\u0441\u0442\u0430: " + config.textColor.label),
                btn -> {
                    config.textColor = config.textColor.next();
                    btn.setMessage(Component.literal("\u0426\u0432\u0435\u0442 \u0442\u0435\u043A\u0441\u0442\u0430: " + config.textColor.label));
                }
        ).bounds(rightX, startY, colWidth, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("\u0420\u0430\u0441\u043F\u043E\u043B\u043E\u0436\u0435\u043D\u0438\u0435: " + config.position.label),
                btn -> {
                    config.position = config.position.next();
                    btn.setMessage(Component.literal("\u0420\u0430\u0441\u043F\u043E\u043B\u043E\u0436\u0435\u043D\u0438\u0435: " + config.position.label));
                }
        ).bounds(rightX, startY + stepY, colWidth, 20).build());

        this.addRenderableWidget(new AbstractSliderButton(
                rightX, startY + stepY * 2, colWidth, 20,
                Component.literal("\u0414\u0430\u043B\u044C\u043D\u043E\u0441\u0442\u044C: " + formatDistance(config.renderDistance)),
                (config.renderDistance - 8) / 120.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(Component.literal("\u0414\u0430\u043B\u044C\u043D\u043E\u0441\u0442\u044C: " + formatDistance(config.renderDistance)));
            }

            @Override
            protected void applyValue() {
                config.renderDistance = 8 + (int) Math.round(this.value * 120.0);
            }
        });

        addYesNoButton(rightX, startY + stepY * 3, colWidth, "\u041F\u043E\u043A\u0430\u0437\u044B\u0432\u0430\u0442\u044C \u0441\u0435\u0431\u044F",
                () -> config.showSelf, v -> config.showSelf = v);
        addYesNoButton(rightX, startY + stepY * 4, colWidth, "\u041F\u043E\u043A\u0430\u0437\u044B\u0432\u0430\u0442\u044C \u0443 \u043F\u0440\u043E\u0442\u0438\u0432\u043D\u0438\u043A\u0430",
                () -> config.showEnemies, v -> config.showEnemies = v);
        addToggleButton(rightX, startY + stepY * 5, colWidth, "\u0411\u0435\u0437 \u0441\u0435\u0440\u0432\u0435\u0440\u0430",
                () -> config.clientFallback, v -> config.clientFallback = v);

        this.addRenderableWidget(Button.builder(
                Component.literal("\u0421\u0431\u0440\u043E\u0441\u0438\u0442\u044C \u0441\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043A\u0443"),
                btn -> {
                    AppleStatsClient.clearAllStats();
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.sendSystemMessage(Component.literal("\u00A7a[AppleStats] \u0412\u0441\u044F \u043B\u043E\u043A\u0430\u043B\u044C\u043D\u0430\u044F \u0441\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043A\u0430 \u0441\u0431\u0440\u043E\u0448\u0435\u043D\u0430."));
                    }
                }
        ).bounds(rightX, startY + stepY * 6, colWidth, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("\u0413\u043E\u0442\u043E\u0432\u043E"),
                btn -> this.onClose()
        ).bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    private void addToggleButton(int x, int y, int width, String label,
                                 BooleanSupplier getter, Consumer<Boolean> setter) {
        this.addRenderableWidget(Button.builder(
                formatOnOff(label, getter.getAsBoolean()),
                btn -> {
                    boolean next = !getter.getAsBoolean();
                    setter.accept(next);
                    btn.setMessage(formatOnOff(label, next));
                }
        ).bounds(x, y, width, 20).build());
    }

    private void addYesNoButton(int x, int y, int width, String label,
                                BooleanSupplier getter, Consumer<Boolean> setter) {
        this.addRenderableWidget(Button.builder(
                formatYesNo(label, getter.getAsBoolean()),
                btn -> {
                    boolean next = !getter.getAsBoolean();
                    setter.accept(next);
                    btn.setMessage(formatYesNo(label, next));
                }
        ).bounds(x, y, width, 20).build());
    }

    private static Component formatOnOff(String label, boolean state) {
        return Component.literal(label + ": " + (state ? "\u00A7a\u0412\u043A\u043B." : "\u00A7c\u0412\u044B\u043A\u043B."));
    }

    private static Component formatYesNo(String label, boolean state) {
        return Component.literal(label + ": " + (state ? "\u00A7a\u0414\u0430" : "\u00A7c\u041D\u0435\u0442"));
    }

    private static String formatDistance(int blocks) {
        int mod100 = blocks % 100;
        int mod10 = blocks % 10;
        if (mod100 > 10 && mod100 < 20) return blocks + " \u0431\u043B\u043E\u043A\u043E\u0432";
        if (mod10 == 1) return blocks + " \u0431\u043B\u043E\u043A";
        if (mod10 >= 2 && mod10 <= 4) return blocks + " \u0431\u043B\u043E\u043A\u0430";
        return blocks + " \u0431\u043B\u043E\u043A\u043E\u0432";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
        graphics.text(this.font, Component.literal("\u00A77\u041F\u0420\u0415\u0414\u041C\u0415\u0422\u042B \u0414\u041B\u042F \u041E\u0422\u0421\u041B\u0415\u0416\u0418\u0412\u0410\u041D\u0418\u042F"),
                this.width / 2 - 205, 30, 0xFFAAAAAA);
        graphics.text(this.font, Component.literal("\u00A77\u0412\u041D\u0415\u0428\u041D\u0418\u0419 \u0412\u0418\u0414"),
                this.width / 2 + 5, 30, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}