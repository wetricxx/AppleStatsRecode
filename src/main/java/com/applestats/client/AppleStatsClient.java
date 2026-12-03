package com.applestats.client;

import com.applestats.config.AppleStatsConfig;
import com.applestats.network.StatsSyncPayload;
import com.applestats.stats.PlayerPvpStats;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public final class AppleStatsClient implements ClientModInitializer {
    public static AppleStatsConfig CONFIG;
    private static final Map<UUID, PlayerPvpStats> CLIENT_STATS = new ConcurrentHashMap<>();
    private static volatile boolean serverSynced = false;
    private static KeyMapping openSettingsKey;

    @Override
    public void onInitializeClient() {
        CONFIG = AppleStatsConfig.load();

        ClientPlayNetworking.registerGlobalReceiver(StatsSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    serverSynced = true;
                    CLIENT_STATS.put(payload.playerUuid(), payload.stats());
                })
        );

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            clearAllStats();
            serverSynced = false;
        });

        openSettingsKey = KeyMappingHelper.registerKeyBinding(new KeyMapping(
                "key.applestats.open_settings",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openSettingsKey.consumeClick()) {
                client.setScreen(new AppleStatsScreen(client.currentScreen));
            }
            ClientFallbackTracker.tick(client);
        });

        LevelExtractionEvents.END_EXTRACTION.register(StatsBillboardRenderer::extract);
        LevelRenderEvents.COLLECT_SUBMITS.register(StatsBillboardRenderer::submit);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("applestats")
                        .executes(ctx -> {
                            ctx.getSource().getClient().execute(() ->
                                    ctx.getSource().getClient().setScreen(new AppleStatsScreen(null)));
                            return 1;
                        })
                        .then(ClientCommands.literal("clear")
                                .executes(ctx -> {
                                    clearAllStats();
                                    ctx.getSource().sendFeedback(Component.literal("\u00A7a[AppleStats] \u041B\u043E\u043A\u0430\u043B\u044C\u043D\u0430\u044F \u0441\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043A\u0430 \u043E\u0447\u0438\u0449\u0435\u043D\u0430."));
                                    return 1;
                                })
                        )
                )
        );
    }

    public static PlayerPvpStats getStats(UUID uuid) {
        return CLIENT_STATS.getOrDefault(uuid, PlayerPvpStats.EMPTY);
    }

    public static void incrementClientStat(UUID uuid, UnaryOperator<PlayerPvpStats> updater) {
        CLIENT_STATS.compute(uuid, (id, current) -> updater.apply(current == null ? PlayerPvpStats.EMPTY : current));
    }

    public static void resetClientStat(UUID uuid) {
        CLIENT_STATS.put(uuid, PlayerPvpStats.EMPTY);
    }

    public static void clearAllStats() {
        CLIENT_STATS.clear();
        ClientFallbackTracker.clear();
    }

    public static boolean isServerSynced() {
        return serverSynced;
    }
}