package com.temog.notminelegacy.mixedblessings.effect;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsSounds;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Freezing's immunities (polar bears, snow golems, strays, the undead) and its 1.5x freeze damage. */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FreezingHandler {

    private FreezingHandler() {}

    public static final TagKey<EntityType<?>> IMMUNE_TO_FREEZING =
            TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(MixedBlessings.MODID, "immune_to_freezing"));

    /** Frost ticks one point of freeze damage is worth: 4 damage lands a victim fully frozen (140). */
    public static final int FROST_PER_DAMAGE = 35;
    /** Duration given to a freeze-damage call that finds the victim not already under Freezing. */
    public static final int CONVERTED_DURATION_TICKS = 100;

    /** True only while vanilla's own fully-frozen damage tick runs; that damage must pass through. */
    private static boolean vanillaFreezeTick;

    public static void setVanillaFreezeTick(boolean value) {
        vanillaFreezeTick = value;
    }

    /**
     * Any other freeze damage (mods, /damage, dispensed sources) is swallowed and re-expressed as the
     * Freezing effect: duration refreshed, frost advanced by phase (damage x 35 ticks), so a big hit
     * enters the late stages at once. Real damage then arrives through the effect's own cadence at
     * 1.5x, never both. Entities that cannot be Frozen keep vanilla behaviour.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFreezeAttack(LivingAttackEvent event) {
        if (vanillaFreezeTick || !event.getSource().is(DamageTypes.FREEZE)) return;
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || entity.getType().is(IMMUNE_TO_FREEZING) || entity.getMobType() == MobType.UNDEAD) return;
        event.setCanceled(true);
        if (!entity.canFreeze()) return;
        MobEffectInstance current = entity.getEffect(MixedBlessingsEffects.FREEZING.get());
        if (current == null || current.getDuration() < CONVERTED_DURATION_TICKS) {
            entity.addEffect(new MobEffectInstance(MixedBlessingsEffects.FREEZING.get(), CONVERTED_DURATION_TICKS, 0, false, true, true));
        }
        float scale = Math.max(0.5F, Math.min(FreezingClimate.MAX_RATE, FreezingClimate.rate(entity)));
        int bump = Math.round(event.getAmount() * FROST_PER_DAMAGE * scale);
        entity.setTicksFrozen(Math.min(entity.getTicksRequiredToFreeze(), entity.getTicksFrozen() + bump));
    }

    /** Vanilla 26.4 plays a sound when Freezing first lands; a refresh of a running effect stays silent. */
    @SubscribeEvent
    public static void onAdded(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide
                || event.getEffectInstance().getEffect() != MixedBlessingsEffects.FREEZING.get()
                || event.getOldEffectInstance() != null) {
            return;
        }
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                MixedBlessingsSounds.FREEZING.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    @SubscribeEvent
    public static void onApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().getEffect() != MixedBlessingsEffects.FREEZING.get()) return;
        LivingEntity entity = event.getEntity();
        if (entity.getType().is(IMMUNE_TO_FREEZING) || entity.getMobType() == MobType.UNDEAD) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity entity = event.getEntity();
        if (event.getSource().is(DamageTypes.FREEZE) && entity.hasEffect(MixedBlessingsEffects.FREEZING.get())) {
            event.setAmount(event.getAmount() * FreezingEffect.DAMAGE_MULTIPLIER);
        }
    }
}
