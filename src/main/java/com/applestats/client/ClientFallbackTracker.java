package com.applestats.client;

import com.applestats.stats.PlayerPvpStats;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientFallbackTracker {
    private static final class TrackState {
        Item lastUsingItem = Items.AIR;
        int usingTicks = 0;
        boolean wasSwinging = false;
        int swingCooldown = 0;
        boolean wasAlive = true;
    }

    private static final Map<UUID, TrackState> STATES = new ConcurrentHashMap<>();

    public static void tick(Minecraft client) {
        if (client.level == null || client.player == null) return;
        if (!AppleStatsClient.CONFIG.clientFallback || AppleStatsClient.isServerSynced()) return;

        for (Player player : client.level.players()) {
            UUID id = player.getUUID();
            TrackState st = STATES.computeIfAbsent(id, k -> new TrackState());

            boolean alive = player.isAlive();
            if (st.wasAlive && !alive) {
                AppleStatsClient.resetClientStat(id);
            }
            st.wasAlive = alive;
            if (!alive) continue;

            if (player.isUsingItem()) {
                Item currentItem = player.getUseItem().getItem();
                if (currentItem != Items.AIR) {
                    if (currentItem != st.lastUsingItem) {
                        st.lastUsingItem = currentItem;
                        st.usingTicks = 1;
                    } else {
                        st.usingTicks++;
                    }
                }
            } else if (st.lastUsingItem != Items.AIR) {
                if (st.usingTicks >= 22) {
                    if (st.lastUsingItem == Items.GOLDEN_APPLE) {
                        AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incGoldenApple);
                    } else if (st.lastUsingItem == Items.ENCHANTED_GOLDEN_APPLE) {
                        AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incEnchantedApple);
                    } else if (st.lastUsingItem == Items.POTION) {
                        AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incPotion);
                    }
                }
                st.lastUsingItem = Items.AIR;
                st.usingTicks = 0;
            }

            if (st.swingCooldown > 0) {
                st.swingCooldown--;
            }

            boolean swingingNow = player.swinging;
            if (!st.wasSwinging && swingingNow && st.swingCooldown == 0) {
                Item main = player.getItemInHand(InteractionHand.MAIN_HAND).getItem();
                Item off = player.getItemInHand(InteractionHand.OFF_HAND).getItem();
                Item used = isTrackedInstantItem(main) ? main : (isTrackedInstantItem(off) ? off : Items.AIR);

                if (used == Items.COBWEB) {
                    AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incCobweb);
                    st.swingCooldown = 4;
                } else if (used == Items.WATER_BUCKET) {
                    AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incWater);
                    st.swingCooldown = 6;
                } else if (used == Items.LAVA_BUCKET) {
                    AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incLava);
                    st.swingCooldown = 6;
                } else if (used == Items.SPLASH_POTION || used == Items.LINGERING_POTION) {
                    AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incPotion);
                    st.swingCooldown = 4;
                }
            }
            st.wasSwinging = swingingNow;
        }
    }

    private static boolean isTrackedInstantItem(Item item) {
        return item == Items.COBWEB
                || item == Items.WATER_BUCKET
                || item == Items.LAVA_BUCKET
                || item == Items.SPLASH_POTION
                || item == Items.LINGERING_POTION;
    }

    public static void clear() {
        STATES.clear();
    }
}