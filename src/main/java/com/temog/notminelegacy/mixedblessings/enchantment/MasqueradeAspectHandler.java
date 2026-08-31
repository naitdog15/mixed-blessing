package com.temog.notminelegacy.mixedblessings.enchantment;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEnchantments;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Handles the Masquerade Aspect weapon enchantment: on a melee hit from an enchanted weapon,
 * applies Masquerade to the struck target, duration scaling with enchantment level.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MasqueradeAspectHandler {

    private MasqueradeAspectHandler() {}

    private static final int DURATION_BASE_TICKS = 100;
    private static final int DURATION_PER_LEVEL_TICKS = 60;

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;

        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (event.getSource().getDirectEntity() != attacker) return;

        int level = EnchantmentHelper.getItemEnchantmentLevel(
                MixedBlessingsEnchantments.MASQUERADE_ASPECT.get(), attacker.getMainHandItem());
        if (level <= 0) return;

        int amplifier = level - 1;
        int duration = DURATION_BASE_TICKS + amplifier * DURATION_PER_LEVEL_TICKS;
        victim.addEffect(new MobEffectInstance(MixedBlessingsEffects.MASQUERADE.get(), duration, amplifier, false, false, true));
    }
}
