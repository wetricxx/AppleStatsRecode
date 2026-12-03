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
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

public final class StatsBillboardRenderer {
    private record BillboardEntry(double x, double y, double z, String text, int textColor, int bgColor) {}

    private static final RenderStateDataKey<List<BillboardEntry>> BILLBOARDS_KEY =
            RenderStateDataKey.create(() -> "applestats:billboards");

    public static void extract(LevelExtractionContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || context.level() == null) return;

        AppleStatsConfig cfg = AppleStatsClient.CONFIG;
        double maxDistSq = (double) cfg.renderDistance * cfg.renderDistance;
        float partialTick = context.deltaTracker().getGameTimeDeltaPartialTick(true);

        int bgColor = (int) (client.options.getBackgroundOpacity(0.25f) * 255.0f) << 24;
        int textColor = 0xFF000000 | cfg.textColor.hex;

        List<BillboardEntry> entries = new ArrayList<>();
        for (Player target : context.level().players()) {
            if (target.isSpectator() || !target.isAlive()) continue;

            boolean isSelf = target == client.player;
            if (isSelf && !cfg.showSelf) continue;
            if (!isSelf && !cfg.showEnemies) continue;
            if (target.distanceToSqr(client.player) > maxDistSq) continue;

            PlayerPvpStats stats = AppleStatsClient.getStats(target.getUUID());
            String formatted = buildStatsLine(stats, cfg);
            if (formatted.isEmpty()) continue;

            Vec3 pos = target.getPosition(partialTick);
            entries.add(new BillboardEntry(
                    pos.x,
                    pos.y + target.getBbHeight() + 0.55 + cfg.position.yOffset,
                    pos.z,
                    formatted,
                    textColor,
                    bgColor
            ));
        }
        context.levelState().setData(BILLBOARDS_KEY, entries);
    }

    public static void submit(LevelRenderContext context) {
        List<BillboardEntry> entries = context.levelState().getData(BILLBOARDS_KEY);
        if (entries == null || entries.isEmpty()) return;

        Vec3 cameraPos = context.levelState().cameraRenderState.pos;
        Quaternionf cameraRot = context.levelState().cameraRenderState.orientation;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        Font font = Minecraft.getInstance().font;

        for (BillboardEntry entry : entries) {
            poseStack.pushPose();
            poseStack.translate(entry.x() - cameraPos.x, entry.y() - cameraPos.y, entry.z() - cameraPos.z);
            poseStack.mulPose(cameraRot);
            poseStack.scale(0.025f, -0.025f, 0.025f);

            FormattedCharSequence seq = Component.literal(entry.text()).getVisualOrderText();
            float x = -font.width(seq) / 2.0f;

            collector.submitText(
                    poseStack,
                    x,
                    0.0f,
                    seq,
                    false,
                    Font.DisplayMode.NORMAL,
                    LightCoordsUtil.FULL_BRIGHT,
                    entry.textColor(),
                    entry.bgColor(),
                    0
            );
            poseStack.popPose();
        }
    }

    private static String buildStatsLine(PlayerPvpStats s, AppleStatsConfig cfg) {
        List<String> parts = new ArrayList<>(7);
        if (cfg.trackGoldenApples && s.goldenApples() > 0) parts.add("\uD83C\uDF4E" + s.goldenApples());
        if (cfg.trackEnchantedApples && s.enchantedApples() > 0) parts.add("\u2728" + s.enchantedApples());
        if (cfg.trackCobweb && s.cobwebs() > 0) parts.add("\uD83D\uDD78" + s.cobwebs());
        if (cfg.trackWater && s.waterBuckets() > 0) parts.add("\uD83D\uDCA7" + s.waterBuckets());
        if (cfg.trackLava && s.lavaBuckets() > 0) parts.add("\uD83D\uDD25" + s.lavaBuckets());
        if (cfg.trackPotions && s.potions() > 0) parts.add("\uD83E\uDDEA" + s.potions());
        if (cfg.trackTotems && s.totems() > 0) parts.add("\u2620" + s.totems());
        return String.join(" ", parts);
    }
}