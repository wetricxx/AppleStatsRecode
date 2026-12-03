package com.applestats;

import com.applestats.network.StatsSyncPayload;
import com.applestats.stats.PlayerPvpStats;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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

    private static final class ServerInvState {
        boolean initialized = false;
        int prevWater = 0;
        int prevLava = 0;
        int prevEmpty = 0;
        int prevCobwebs = 0;
        int prevSplash = 0;
        int cobwebUsedTicks = 0;
        int splashUsedTicks = 0;
    }

    private static final Map<UUID, PlayerPvpStats> SERVER_STATS = new ConcurrentHashMap<>();
    private static final Map<UUID, ServerInvState> INV_STATES = new ConcurrentHashMap<>();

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
            if (player.getItemInHand(hand).getItem() == Items.COBWEB) {
                INV_STATES.computeIfAbsent(serverPlayer.getUUID(), k -> new ServerInvState()).cobwebUsedTicks = 2;
            }
            return InteractionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.PASS;
            }
            Item item = player.getItemInHand(hand).getItem();
            if (item == Items.SPLASH_POTION || item == Items.LINGERING_POTION) {
                INV_STATES.computeIfAbsent(serverPlayer.getUUID(), k -> new ServerInvState()).splashUsedTicks = 2;
            }
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
    }

    private void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerInvState st = INV_STATES.computeIfAbsent(player.getUUID(), k -> new ServerInvState());

            Inventory inv = player.getInventory();
            ItemStack carried = player.containerMenu.getCarried();
            int currWater = countItem(inv, carried, Items.WATER_BUCKET);
            int currLava = countItem(inv, carried, Items.LAVA_BUCKET);
            int currEmpty = countItem(inv, carried, Items.BUCKET);
            int currCobwebs = countItem(inv, carried, Items.COBWEB);
            int currSplash = countItem(inv, carried, Items.SPLASH_POTION)
                    + countItem(inv, carried, Items.LINGERING_POTION);

            if (!st.initialized || !player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) {
                st.prevWater = currWater;
                st.prevLava = currLava;
                st.prevEmpty = currEmpty;
                st.prevCobwebs = currCobwebs;
                st.prevSplash = currSplash;
                st.cobwebUsedTicks = 0;
                st.splashUsedTicks = 0;
                st.initialized = true;
                continue;
            }

            int dWater = currWater - st.prevWater;
            int dLava = currLava - st.prevLava;
            int dEmpty = currEmpty - st.prevEmpty;

            int waterDelta = 0;
            if (dWater < 0 && dEmpty > 0) {
                waterDelta += Math.min(-dWater, dEmpty);
            } else if (dWater > 0 && dEmpty < 0) {
                waterDelta -= Math.min(dWater, -dEmpty);
            }

            int lavaDelta = 0;
            if (dLava < 0 && dEmpty > 0) {
                lavaDelta += Math.min(-dLava, dEmpty);
            } else if (dLava > 0 && dEmpty < 0) {
                lavaDelta -= Math.min(dLava, -dEmpty);
            }

            boolean cobwebPlaced = st.cobwebUsedTicks > 0 && currCobwebs < st.prevCobwebs;
            boolean splashThrown = st.splashUsedTicks > 0 && currSplash < st.prevSplash;

            if (waterDelta != 0 || lavaDelta != 0 || cobwebPlaced || splashThrown) {
                final int fw = waterDelta;
                final int fl = lavaDelta;
                updateStats(player, current -> {
                    PlayerPvpStats next = current;
                    for (int i = 0; i < fw; i++) next = next.incWater();
                    for (int i = 0; i < -fw; i++) next = next.decWater();
                    for (int i = 0; i < fl; i++) next = next.incLava();
                    for (int i = 0; i < -fl; i++) next = next.decLava();
                    if (cobwebPlaced) next = next.incCobweb();
                    if (splashThrown) next = next.incPotion();
                    return next;
                });
            }

            st.prevWater = currWater;
            st.prevLava = currLava;
            st.prevEmpty = currEmpty;
            st.prevCobwebs = currCobwebs;
            st.prevSplash = currSplash;
            if (st.cobwebUsedTicks > 0) st.cobwebUsedTicks--;
            if (st.splashUsedTicks > 0) st.splashUsedTicks--;
        }
    }

    private static int countItem(Inventory inv, ItemStack carried, Item target) {
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(target)) {
                total += stack.getCount();
            }
        }
        if (carried.is(target)) {
            total += carried.getCount();
        }
        return total;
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
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                INV_STATES.remove(handler.getPlayer().getUUID())
        );
    }

    private void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("applestats")
                        .then(Commands.literal("reset")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayer();
                                    if (player == null) {
                                        return 0;
                                    }
                                    resetStats(player);
                                    ctx.getSource().sendSuccess(() -> Component.literal("§a[AppleStats] Ваша статистика сброшена."), false);
                                    return 1;
                                })
                                .then(Commands.argument("target", EntityArgument.player())
                                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                            resetStats(target);
                                            ctx.getSource().sendSuccess(() -> Component.literal("§a[AppleStats] Статистика игрока " + target.getName().getString() + " сброшена."), true);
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
