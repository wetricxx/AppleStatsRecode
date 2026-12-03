package com.applestats.stats;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record PlayerPvpStats(
        int goldenApples,
        int enchantedApples,
        int cobwebs,
        int waterBuckets,
        int lavaBuckets,
        int potions,
        int totems) {

    public static final PlayerPvpStats EMPTY = new PlayerPvpStats(0, 0, 0, 0, 0, 0, 0);

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerPvpStats> CODEC = StreamCodec.of(
            (buf, stats) -> {
                buf.writeVarInt(stats.goldenApples());
                buf.writeVarInt(stats.enchantedApples());
                buf.writeVarInt(stats.cobwebs());
                buf.writeVarInt(stats.waterBuckets());
                buf.writeVarInt(stats.lavaBuckets());
                buf.writeVarInt(stats.potions());
                buf.writeVarInt(stats.totems());
            },
            buf -> new PlayerPvpStats(
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            )
    );

    public PlayerPvpStats incGoldenApple() {
        return new PlayerPvpStats(goldenApples + 1, enchantedApples, cobwebs, waterBuckets, lavaBuckets, potions, totems);
    }

    public PlayerPvpStats incEnchantedApple() {
        return new PlayerPvpStats(goldenApples, enchantedApples + 1, cobwebs, waterBuckets, lavaBuckets, potions, totems);
    }

    public PlayerPvpStats incCobweb() {
        return new PlayerPvpStats(goldenApples, enchantedApples, cobwebs + 1, waterBuckets, lavaBuckets, potions, totems);
    }

    public PlayerPvpStats incWater() {
        return new PlayerPvpStats(goldenApples, enchantedApples, cobwebs, waterBuckets + 1, lavaBuckets, potions, totems);
    }

    public PlayerPvpStats decWater() {
        return waterBuckets > 0
                ? new PlayerPvpStats(goldenApples, enchantedApples, cobwebs, waterBuckets - 1, lavaBuckets, potions, totems)
                : this;
    }

    public PlayerPvpStats incLava() {
        return new PlayerPvpStats(goldenApples, enchantedApples, cobwebs, waterBuckets, lavaBuckets + 1, potions, totems);
    }

    public PlayerPvpStats decLava() {
        return lavaBuckets > 0
                ? new PlayerPvpStats(goldenApples, enchantedApples, cobwebs, waterBuckets, lavaBuckets - 1, potions, totems)
                : this;
    }

    public PlayerPvpStats incPotion() {
        return new PlayerPvpStats(goldenApples, enchantedApples, cobwebs, waterBuckets, lavaBuckets, potions + 1, totems);
    }

    public PlayerPvpStats incTotem() {
        return new PlayerPvpStats(goldenApples, enchantedApples, cobwebs, waterBuckets, lavaBuckets, potions, totems + 1);
    }

    public boolean isEmpty() {
        return goldenApples == 0 && enchantedApples == 0 && cobwebs == 0
                && waterBuckets == 0 && lavaBuckets == 0 && potions == 0 && totems == 0;
    }
}
