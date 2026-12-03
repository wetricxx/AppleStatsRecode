package com.applestats.client;

import com.applestats.config.AppleStatsConfig;
import com.applestats.stats.PlayerPvpStats;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

public final class StatsBillboardRenderer {
    private static final float TEXT_SCALE = 0.025f;
    private static final float ICON_PX = 10.0f;
    private static final float ICON_GAP_PX = 1.5f;
    private static final float ITEM_GAP_PX = 5.0f;

    private record StatBadge(ItemStackRenderState itemState, String countText, float textWidthPx) {}
    private record BillboardEntry(double x, double y, double z, List<StatBadge> badges, int textColor) {}

    private static final RenderStateDataKey<List<BillboardEntry>> BILLBOARDS_KEY =
            RenderStateDataKey.create(() -> "applestats:billboards");

    private static ItemStack[] iconTemplates;

    private static ItemStack[] getIconTemplates() {
        if (iconTemplates == null) {
            iconTemplates = new ItemStack[] {
                    new ItemStack(Items.GOLDEN_APPLE),
                    new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                    new ItemStack(Items.COBWEB),
                    new ItemStack(Items.WATER_BUCKET),
                    new ItemStack(Items.LAVA_BUCKET),
                    PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING),
                    new ItemStack(Items.TOTEM_OF_UNDYING)
            };
        }
        return iconTemplates;
    }

    public static void extract(LevelExtractionContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || context.level() == null) return;

        AppleStatsConfig cfg = AppleStatsClient.CONFIG;
        double maxDistSq = (double) cfg.renderDistance * cfg.renderDistance;
        float partialTick = context.deltaTracker().getGameTimeDeltaPartialTick(true);
        int textColor = 0xFF000000 | cfg.textColor.hex;

        Font font = client.font;
        ItemModelResolver resolver = client.getItemModelResolver();
        ItemStack[] icons = getIconTemplates();

        List<BillboardEntry> entries = new ArrayList<>();
        for (Player target : context.level().players()) {
            if (target.isSpectator() || !target.isAlive()) continue;

            boolean isSelf = target == client.player;
            if (isSelf && !cfg.showSelf) continue;
            if (!isSelf && !cfg.showEnemies) continue;
            if (target.distanceToSqr(client.player) > maxDistSq) continue;

            PlayerPvpStats s = AppleStatsClient.getStats(target.getUUID());
            List<StatBadge> badges = new ArrayList<>(7);

            addBadgeIfActive(badges, cfg.trackGoldenApples, s.goldenApples(), icons[0], resolver, context, font);
            addBadgeIfActive(badges, cfg.trackEnchantedApples, s.enchantedApples(), icons[1], resolver, context, font);
            addBadgeIfActive(badges, cfg.trackCobweb, s.cobwebs(), icons[2], resolver, context, font);
            addBadgeIfActive(badges, cfg.trackWater, s.waterBuckets(), icons[3], resolver, context, font);
            addBadgeIfActive(badges, cfg.trackLava, s.lavaBuckets(), icons[4], resolver, context, font);
            addBadgeIfActive(badges, cfg.trackPotions, s.potions(), icons[5], resolver, context, font);
            addBadgeIfActive(badges, cfg.trackTotems, s.totems(), icons[6], resolver, context, font);

            if (badges.isEmpty()) continue;

            Vec3 pos = target.getPosition(partialTick);
            entries.add(new BillboardEntry(
                    pos.x,
                    pos.y + target.getBbHeight() + 0.58 + cfg.position.yOffset,
                    pos.z,
                    badges,
                    textColor
            ));
        }
        context.levelState().setData(BILLBOARDS_KEY, entries);
    }

    private static void addBadgeIfActive(
            List<StatBadge> out,
            boolean enabled,
            int count,
            ItemStack iconStack,
            ItemModelResolver resolver,
            LevelExtractionContext context,
            Font font
    ) {
        if (!enabled || count <= 0) return;

        ItemStackRenderState itemState = new ItemStackRenderState();
        resolver.updateForTopItem(itemState, iconStack, ItemDisplayContext.FIXED, context.level(), null, 0);

        String countText = String.valueOf(count);
        float textWidth = font.width(countText);
        out.add(new StatBadge(itemState, countText, textWidth));
    }

    public static void submit(LevelRenderContext context) {
        List<BillboardEntry> entries = context.levelState().getData(BILLBOARDS_KEY);
        if (entries == null || entries.isEmpty()) return;

        Vec3 cameraPos = context.levelState().cameraRenderState.pos;
        Quaternionf cameraRot = context.levelState().cameraRenderState.orientation;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();

        for (BillboardEntry entry : entries) {
            List<StatBadge> badges = entry.badges();
            float totalWidthPx = 0.0f;
            for (int i = 0; i < badges.size(); i++) {
                if (i > 0) totalWidthPx += ITEM_GAP_PX;
                totalWidthPx += ICON_PX + ICON_GAP_PX + badges.get(i).textWidthPx();
            }

            poseStack.pushPose();
            poseStack.translate(entry.x() - cameraPos.x, entry.y() - cameraPos.y, entry.z() - cameraPos.z);
            poseStack.mulPose(cameraRot);

            float cursorPx = -totalWidthPx / 2.0f;
            for (StatBadge badge : badges) {
                float iconCenterPx = cursorPx + ICON_PX / 2.0f;
                float textStartPx = cursorPx + ICON_PX + ICON_GAP_PX;

                poseStack.pushPose();
                poseStack.translate(iconCenterPx * TEXT_SCALE, 0.0f, 0.0f);
                float iconScale = ICON_PX * TEXT_SCALE;
                poseStack.scale(iconScale, iconScale, 0.02f);
                badge.itemState().submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
                FormattedCharSequence seq = Component.literal(badge.countText()).getVisualOrderText();
                collector.submitText(
                        poseStack,
                        textStartPx,
                        -4.0f,
                        seq,
                        true,
                        Font.DisplayMode.NORMAL,
                        LightCoordsUtil.FULL_BRIGHT,
                        entry.textColor(),
                        0,
                        0
                );
                poseStack.popPose();

                cursorPx += ICON_PX + ICON_GAP_PX + badge.textWidthPx() + ITEM_GAP_PX;
            }

            poseStack.popPose();
        }
    }
}
