package com.applestats.client;

import com.applestats.config.AppleStatsConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class AppleStatsScreen extends Screen {
    private final Screen parent;
    private final AppleStatsConfig config;
    private ItemStack[] guiIcons;

    public AppleStatsScreen(Screen parent) {
        super(Component.literal("APPLESTATS — Настройки"));
        this.parent = parent;
        this.config = AppleStatsClient.CONFIG;
    }

    @Override
    protected void init() {
        this.guiIcons = new ItemStack[] {
                new ItemStack(Items.GOLDEN_APPLE),
                new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                new ItemStack(Items.COBWEB),
                new ItemStack(Items.WATER_BUCKET),
                new ItemStack(Items.LAVA_BUCKET),
                PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING),
                new ItemStack(Items.TOTEM_OF_UNDYING)
        };

        int leftX = this.width / 2 - 200;
        int rightX = this.width / 2 + 10;
        int colWidth = 195;
        int startY = 44;
        int stepY = 23;

        addToggleButton(leftX, startY, colWidth, "Золотые яблоки",
                () -> config.trackGoldenApples, v -> config.trackGoldenApples = v);
        addToggleButton(leftX, startY + stepY, colWidth, "Зачарованные яблоки",
                () -> config.trackEnchantedApples, v -> config.trackEnchantedApples = v);
        addToggleButton(leftX, startY + stepY * 2, colWidth, "Паутина",
                () -> config.trackCobweb, v -> config.trackCobweb = v);
        addToggleButton(leftX, startY + stepY * 3, colWidth, "Вода",
                () -> config.trackWater, v -> config.trackWater = v);
        addToggleButton(leftX, startY + stepY * 4, colWidth, "Лава",
                () -> config.trackLava, v -> config.trackLava = v);
        addToggleButton(leftX, startY + stepY * 5, colWidth, "Зелья",
                () -> config.trackPotions, v -> config.trackPotions = v);
        addToggleButton(leftX, startY + stepY * 6, colWidth, "Тотемы",
                () -> config.trackTotems, v -> config.trackTotems = v);

        this.addRenderableWidget(Button.builder(
                Component.literal("Цвет текста: " + config.textColor.label),
                btn -> {
                    config.textColor = config.textColor.next();
                    btn.setMessage(Component.literal("Цвет текста: " + config.textColor.label));
                }
        ).bounds(rightX, startY, colWidth, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Расположение: " + config.position.label),
                btn -> {
                    config.position = config.position.next();
                    btn.setMessage(Component.literal("Расположение: " + config.position.label));
                }
        ).bounds(rightX, startY + stepY, colWidth, 20).build());

        this.addRenderableWidget(new AbstractSliderButton(
                rightX, startY + stepY * 2, colWidth, 20,
                Component.literal("Дальность: " + formatDistance(config.renderDistance)),
                (config.renderDistance - 8) / 120.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(Component.literal("Дальность: " + formatDistance(config.renderDistance)));
            }

            @Override
            protected void applyValue() {
                config.renderDistance = 8 + (int) Math.round(this.value * 120.0);
            }
        });

        addYesNoButton(rightX, startY + stepY * 3, colWidth, "Показывать себя",
                () -> config.showSelf, v -> config.showSelf = v);
        addYesNoButton(rightX, startY + stepY * 4, colWidth, "Показывать у противника",
                () -> config.showEnemies, v -> config.showEnemies = v);
        addToggleButton(rightX, startY + stepY * 5, colWidth, "Без сервера",
                () -> config.clientFallback, v -> config.clientFallback = v);

        this.addRenderableWidget(Button.builder(
                Component.literal("Сбросить статистику"),
                btn -> {
                    AppleStatsClient.clearAllStats();
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.sendSystemMessage(Component.literal("§a[AppleStats] Вся локальная статистика сброшена."));
                    }
                }
        ).bounds(rightX, startY + stepY * 6, colWidth, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Готово"),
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
        return Component.literal(label + ": " + (state ? "§aВкл." : "§cВыкл."));
    }

    private static Component formatYesNo(String label, boolean state) {
        return Component.literal(label + ": " + (state ? "§aДа" : "§cНет"));
    }

    private static String formatDistance(int blocks) {
        int mod100 = blocks % 100;
        int mod10 = blocks % 10;
        if (mod100 > 10 && mod100 < 20) return blocks + " блоков";
        if (mod10 == 1) return blocks + " блок";
        if (mod10 >= 2 && mod10 <= 4) return blocks + " блока";
        return blocks + " блоков";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
        graphics.text(this.font, Component.literal("§7ПРЕДМЕТЫ ДЛЯ ОТСЛЕЖИВАНИЯ"),
                this.width / 2 - 200, 30, 0xFFAAAAAA);
        graphics.text(this.font, Component.literal("§7ВНЕШНИЙ ВИД"),
                this.width / 2 + 10, 30, 0xFFAAAAAA);

        if (this.guiIcons != null) {
            int iconX = this.width / 2 - 220;
            int startY = 46;
            int stepY = 23;
            for (int i = 0; i < this.guiIcons.length; i++) {
                graphics.item(this.guiIcons[i], iconX, startY + stepY * i);
            }
        }
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
