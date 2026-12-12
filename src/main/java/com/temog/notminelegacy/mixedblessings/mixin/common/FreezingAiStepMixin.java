package com.temog.notminelegacy.mixedblessings.mixin.common;

import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import com.temog.notminelegacy.mixedblessings.effect.FreezingHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class FreezingAiStepMixin {

    // The first hurt() in aiStep is vanilla's fully-frozen damage tick; flag it so the freeze-damage
    // interceptor lets it through instead of converting it back into the effect.
    @Redirect(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", ordinal = 0))
    private boolean mixedblessings$flagVanillaFreezeTick(LivingEntity self, DamageSource source, float amount) {
        FreezingHandler.setVanillaFreezeTick(true);
        try {
            return self.hurt(source, amount);
        } finally {
            FreezingHandler.setVanillaFreezeTick(false);
        }
    }

    // aiStep calls setTicksFrozen twice in its freezing block: ordinal 0 is the powder-snow gain,
    // ordinal 1 is the thaw (ticks - 2). Under Freezing the thaw is skipped; the effect itself adds the frost.
    @Redirect(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setTicksFrozen(I)V", ordinal = 1))
    private void mixedblessings$noThawWhileFreezing(LivingEntity self, int ticks) {
        if (self.canFreeze() && self.hasEffect(MixedBlessingsEffects.FREEZING.get())) return;
        self.setTicksFrozen(ticks);
    }
}
