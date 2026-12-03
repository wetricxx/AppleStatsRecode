package com.applestats.mixin;

import com.applestats.client.AppleStatsClient;
import com.applestats.stats.PlayerPvpStats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class ClientLivingEntityMixin {
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void applestats$onHandleEntityEvent(byte id, CallbackInfo ci) {
        if (id == (byte) 35 && (Object) this instanceof Player player) {
            if (AppleStatsClient.CONFIG.clientFallback && !AppleStatsClient.isServerSynced()) {
                AppleStatsClient.incrementClientStat(player.getUUID(), PlayerPvpStats::incTotem);
            }
        }
    }
}