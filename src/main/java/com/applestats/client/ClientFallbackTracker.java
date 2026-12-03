package com.applestats.client;

import com.applestats.stats.PlayerPvpStats;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientFallbackTracker {
    private static final class TrackState {
        Item lastUsingItem = Items.AIR;
        int usingTicks = 0;
        boolean wasAlive = true;

        boolean localInitialized = false;
        int prevWater = 0;
        int prevLava = 0;
        int prevEmpty = 0;
        int prevCobwebs = 0;
        int prevSplash = 0;
        int recentUseTicks = 0;

        boolean remoteInitialized = false;
        Item prevMainItem = Items.AIR;
        int prevMainCount = 0;
        Item prevOffItem = Items.AIR;
        int prevOffCount = 0;
        int recentSwingTicks = 0;
        int pendingWaterPour = 0;
        int pendingWaterPickup = 0;
        int pendingLavaPour = 0;
        int pendingLavaPickup = 0;
        int prevNearbyCobwebs = -1;
        int cobwebSwingWatch = 0;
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
            if (!alive) {
                st.localInitialized = false;
                st.remoteInitialized = false;
                continue;
            }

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

            if (player == client.player) {
                trackLocalInventory(client, player, st);
            } else {
                trackRemoteHands(client.level, player, st);
            }
        }
    }

    private static void trackLocalInventory(Minecraft client, Player player, TrackState st) {
        if (client.options.keyUse.isDown() || player.swinging) {
            st.recentUseTicks = 4;
        } else if (st.recentUseTicks > 0) {
            st.recentUseTicks--;
        }

        Inventory inv = player.getInventory();
        ItemStack carried = player.containerMenu.getCarried();
        int currWater = countItem(inv, carried, Items.WATER_BUCKET);
        int currLava = countItem(inv, carried, Items.LAVA_BUCKET);
        int currEmpty = countItem(inv, carried, Items.BUCKET);
        int currCobwebs = countItem(inv, carried, Items.COBWEB);
        int currSplash = countItem(inv, carried, Items.SPLASH_POTION)
                + countItem(inv, carried, Items.LINGERING_POTION);

        if (!st.localInitialized || client.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
            st.prevWater = currWater;
            st.prevLava = currLava;
            st.prevEmpty = currEmpty;
            st.prevCobwebs = currCobwebs;
            st.prevSplash = currSplash;
            st.localInitialized = true;
            return;
        }

        UUID id = player.getUUID();
        int dWater = currWater - st.prevWater;
        int dLava = currLava - st.prevLava;
        int dEmpty = currEmpty - st.prevEmpty;

        if (dWater < 0 && dEmpty > 0) {
            int n = Math.min(-dWater, dEmpty);
            for (int i = 0; i < n; i++) AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incWater);
        } else if (dWater > 0 && dEmpty < 0) {
            int n = Math.min(dWater, -dEmpty);
            for (int i = 0; i < n; i++) AppleStatsClient.decrementWater(id);
        }

        if (dLava < 0 && dEmpty > 0) {
            int n = Math.min(-dLava, dEmpty);
            for (int i = 0; i < n; i++) AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incLava);
        } else if (dLava > 0 && dEmpty < 0) {
            int n = Math.min(dLava, -dEmpty);
            for (int i = 0; i < n; i++) AppleStatsClient.decrementLava(id);
        }

        if (st.recentUseTicks > 0 && !client.options.keyDrop.isDown()) {
            if (currCobwebs < st.prevCobwebs) {
                AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incCobweb);
            }
            if (currSplash < st.prevSplash) {
                AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incPotion);
            }
        }

        st.prevWater = currWater;
        st.prevLava = currLava;
        st.prevEmpty = currEmpty;
        st.prevCobwebs = currCobwebs;
        st.prevSplash = currSplash;
    }

    private static void trackRemoteHands(Level level, Player player, TrackState st) {
        ItemStack mainStack = player.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack offStack = player.getItemInHand(InteractionHand.OFF_HAND);
        Item currMain = mainStack.getItem();
        int currMainCount = mainStack.getCount();
        Item currOff = offStack.getItem();
        int currOffCount = offStack.getCount();

        if (player.swinging) {
            st.recentSwingTicks = 6;
        } else if (st.recentSwingTicks > 0) {
            st.recentSwingTicks--;
        }

        if (!st.remoteInitialized) {
            st.prevMainItem = currMain;
            st.prevMainCount = currMainCount;
            st.prevOffItem = currOff;
            st.prevOffCount = currOffCount;
            st.remoteInitialized = true;
            return;
        }

        UUID id = player.getUUID();

        checkRemoteBucketTransition(st, st.prevMainItem, currMain);
        checkRemoteBucketTransition(st, st.prevOffItem, currOff);

        if (st.pendingWaterPour > 0) {
            if (st.recentSwingTicks > 0) {
                AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incWater);
                st.pendingWaterPour = 0;
            } else {
                st.pendingWaterPour--;
            }
        }
        if (st.pendingWaterPickup > 0) {
            if (st.recentSwingTicks > 0) {
                AppleStatsClient.decrementWater(id);
                st.pendingWaterPickup = 0;
            } else {
                st.pendingWaterPickup--;
            }
        }
        if (st.pendingLavaPour > 0) {
            if (st.recentSwingTicks > 0) {
                AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incLava);
                st.pendingLavaPour = 0;
            } else {
                st.pendingLavaPour--;
            }
        }
        if (st.pendingLavaPickup > 0) {
            if (st.recentSwingTicks > 0) {
                AppleStatsClient.decrementLava(id);
                st.pendingLavaPickup = 0;
            } else {
                st.pendingLavaPickup--;
            }
        }

        if (st.recentSwingTicks > 0) {
            if (isSplash(st.prevMainItem) && (currMain == Items.AIR || (currMain == st.prevMainItem && currMainCount < st.prevMainCount))) {
                AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incPotion);
            } else if (isSplash(st.prevOffItem) && (currOff == Items.AIR || (currOff == st.prevOffItem && currOffCount < st.prevOffCount))) {
                AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incPotion);
            }
        }

        boolean holdingCobweb = currMain == Items.COBWEB || currOff == Items.COBWEB
                || st.prevMainItem == Items.COBWEB || st.prevOffItem == Items.COBWEB;
        if (holdingCobweb) {
            int nearby = countNearbyCobwebs(level, player);
            if (player.swinging && player.swingTime == 1) {
                st.cobwebSwingWatch = 3;
            }
            if (st.cobwebSwingWatch > 0) {
                if (st.prevNearbyCobwebs >= 0 && nearby > st.prevNearbyCobwebs) {
                    AppleStatsClient.incrementClientStat(id, PlayerPvpStats::incCobweb);
                    st.cobwebSwingWatch = 0;
                } else {
                    st.cobwebSwingWatch--;
                }
            }
            st.prevNearbyCobwebs = nearby;
        } else {
            st.prevNearbyCobwebs = -1;
            st.cobwebSwingWatch = 0;
        }

        st.prevMainItem = currMain;
        st.prevMainCount = currMainCount;
        st.prevOffItem = currOff;
        st.prevOffCount = currOffCount;
    }

    private static void checkRemoteBucketTransition(TrackState st, Item prev, Item curr) {
        if (prev == Items.WATER_BUCKET && curr == Items.BUCKET) {
            st.pendingWaterPour = 3;
        } else if (prev == Items.BUCKET && curr == Items.WATER_BUCKET) {
            st.pendingWaterPickup = 3;
        } else if (prev == Items.LAVA_BUCKET && curr == Items.BUCKET) {
            st.pendingLavaPour = 3;
        } else if (prev == Items.BUCKET && curr == Items.LAVA_BUCKET) {
            st.pendingLavaPickup = 3;
        }
    }

    private static boolean isSplash(Item item) {
        return item == Items.SPLASH_POTION || item == Items.LINGERING_POTION;
    }

    private static int countNearbyCobwebs(Level level, Player player) {
        BlockPos base = player.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int count = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -1; dy <= 3; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    pos.set(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                    if (level.getBlockState(pos).is(Blocks.COBWEB)) {
                        count++;
                    }
                }
            }
        }
        return count;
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

    public static void clear() {
        STATES.clear();
    }
}
