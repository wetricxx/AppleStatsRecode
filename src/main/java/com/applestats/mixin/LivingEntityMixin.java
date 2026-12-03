package com.applestats.mixin;

import com.applestats.AppleStats;
import com.applestats.stats.PlayerPvpStats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void applestats$onConsumeItem(CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayer player)) {
            return;
        }
        Item item = player.getUseItem().getItem();
        if (item == Items.GOLDEN_APPLE) {
            AppleStats.updateStats(player, PlayerPvpStats::incGoldenApple);
        } else if (item == Items.ENCHANTED_GOLDEN_APPLE) {
            AppleStats.updateStats(player, PlayerPvpStats::incEnchantedApple);
        } else if (item == Items.POTION) {
            AppleStats.updateStats(player, PlayerPvpStats::incPotion);
        }
    }
}