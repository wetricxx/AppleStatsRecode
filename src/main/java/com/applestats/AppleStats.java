package com.applestats;

import com.applestats.network.StatsSyncPayload;
import com.applestats.stats.PlayerPvpStats;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public final class AppleStats implements ModInitializer {
    public static final String MOD_ID = "applestats";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final Map<UUID, PlayerPvpStats> SERVER_STATS = new ConcurrentHashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(StatsSyncPayload.TYPE, StatsSyncPayload.CODEC);

        registerUsageTrackers();
        registerDeathAndTotemHooks();
        registerNetworkSync();
        registerCommands();

        LOGGER.info("AppleStats initialized.");
    }

    private void registerUsageTrackers() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.PASS;
            }
            Item item = player.getItemInHand(hand).getItem();
            if (item == Items.COBWEB) {
                updateStats(serverPlayer, PlayerPvpStats::incCobweb);
            }
            return InteractionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.PASS;
            }
            Item item = player.getItemInHand(hand).getItem();
            if (item == Items.WATER_BUCKET) {
                updateStats(serverPlayer, PlayerPvpStats::incWater);
            } else if (item == Items.LAVA_BUCKET) {
                updateStats(serverPlayer, PlayerPvpStats::incLava);
            } else if (item == Items.SPLASH_POTION || item == Items.LINGERING_POTION) {
                updateStats(serverPlayer, PlayerPvpStats::incPotion);
            }
            return InteractionResult.PASS;
        });
    }

    private void registerDeathAndTotemHooks() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (entity instanceof ServerPlayer player) {
                boolean hasTotem = player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.TOTEM_OF_UNDYING)
                        || player.getItemInHand(InteractionHand.OFF_HAND).is(Items.TOTEM_OF_UNDYING);
                if (hasTotem) {
                    updateStats(player, PlayerPvpStats::incTotem);
                }
            }
            return true;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                resetStats(player);
            }
        });
    }

    private void registerNetworkSync() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                SERVER_STATS.forEach((uuid, stats) -> sender.sendPacket(new StatsSyncPayload(uuid, stats)))
        );
    }

    private void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("applestats")
                        .then(Commands.literal("reset")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrThrow();
                                    resetStats(player);
                                    ctx.getSource().sendSuccess(() -> Component.literal("\u00A7a[AppleStats] \u0412\u0430\u0448\u0430 \u0441\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043A\u0430 \u0441\u0431\u0440\u043E\u0448\u0435\u043D\u0430."), false);
                                    return 1;
                                })
                                .then(Commands.argument("target", EntityArgument.player())
                                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                            resetStats(target);
                                            ctx.getSource().sendSuccess(() -> Component.literal("\u00A7a[AppleStats] \u0421\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043A\u0430 \u0438\u0433\u0440\u043E\u043A\u0430 " + target.getName().getString() + " \u0441\u0431\u0440\u043E\u0448\u0435\u043D\u0430."), true);
                                            return 1;
                                        })
                                )
                        )
                )
        );
    }

    public static void updateStats(ServerPlayer player, UnaryOperator<PlayerPvpStats> updater) {
        PlayerPvpStats updated = SERVER_STATS.compute(player.getUUID(),
                (uuid, current) -> updater.apply(current == null ? PlayerPvpStats.EMPTY : current));
        broadcastStats(player.level().getServer(), player.getUUID(), updated);
    }

    public static void resetStats(ServerPlayer player) {
        SERVER_STATS.put(player.getUUID(), PlayerPvpStats.EMPTY);
        broadcastStats(player.level().getServer(), player.getUUID(), PlayerPvpStats.EMPTY);
    }

    private static void broadcastStats(MinecraftServer server, UUID targetUuid, PlayerPvpStats stats) {
        if (server == null) return;
        StatsSyncPayload payload = new StatsSyncPayload(targetUuid, stats);
        for (ServerPlayer viewer : PlayerLookup.all(server)) {
            ServerPlayNetworking.send(viewer, payload);
        }
    }
}