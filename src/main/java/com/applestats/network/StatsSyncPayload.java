package com.applestats.network;

import com.applestats.AppleStats;
import com.applestats.stats.PlayerPvpStats;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public record StatsSyncPayload(UUID playerUuid, PlayerPvpStats stats) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StatsSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(AppleStats.MOD_ID, "stats_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StatsSyncPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, StatsSyncPayload::playerUuid,
            PlayerPvpStats.CODEC, StatsSyncPayload::stats,
            StatsSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}