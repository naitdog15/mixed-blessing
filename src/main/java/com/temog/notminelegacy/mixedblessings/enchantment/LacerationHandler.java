package com.temog.notminelegacy.mixedblessings.enchantment;

import java.util.ArrayList;
import java.util.List;

import com.temog.notminelegacy.effect.EffectApplyContext;
import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.compat.ContrabandCutlass;
import com.temog.notminelegacy.mixedblessings.effect.BleedingWounds;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEnchantments;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Laceration proc: on a melee hit, a chance (scaling with level) to apply Bleeding at the
 * matching amplifier. Chance and duration are tuning defaults, not ratified.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LacerationHandler {

    private LacerationHandler() {}

    private static final float CHANCE_PER_LEVEL = 0.25F;
    private static final int DURATION_BASE_TICKS = 200;
    private static final int DURATION_PER_LEVEL_TICKS = 100;
    // Contraband cutlass (no enchantment needed): own proc rates, level by hit type, a harsher wound bracket.
    private static final float CUTLASS_CHANCE = 0.20F;
    private static final float CUTLASS_BACKSTAB_CHANCE = 0.85F;
    private static final int CUTLASS_BACKSTAB_AMPLIFIER = 1;
    /** Wound depth is +5 points of the hit's damage share (25/50/75% -> 30/55/80%); as a damage scale per level. */
    private static final float[] CUTLASS_DEPTH_SCALE = { 0.30F / 0.25F, 0.55F / 0.50F, 0.80F / 0.75F };
    private static final List<PendingHit> PENDING = new ArrayList<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !Float.isFinite(event.getAmount())
                || event.getAmount() <= 0F || !BleedingWounds.canDrain(victim)) return;

        // After armour, resistance and absorption; direct-entity equality alone also admits thorns.
        DamageSource source = event.getSource();
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MOB_ATTACK)
                && !source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)) return;
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == victim) return;
        if (source.getDirectEntity() != attacker) return;

        // Only the first hit on a clean target sizes the wound; a bleeding target is not re-rolled, refreshed or upgraded.
        if (victim.hasEffect(MixedBlessingsEffects.BLEEDING.get())) return;
        if (ContrabandCutlass.isCutlass(attacker.getMainHandItem())) {
            boolean backstab = ContrabandCutlass.isBackstabThisTick(attacker);
            int amplifier = backstab ? CUTLASS_BACKSTAB_AMPLIFIER : 0;
            PENDING.add(new PendingHit(event, attacker, backstab ? CUTLASS_BACKSTAB_CHANCE : CUTLASS_CHANCE,
                    amplifier, CUTLASS_DEPTH_SCALE[amplifier], true));
            return;
        }
        int level = EnchantmentHelper.getItemEnchantmentLevel(
                MixedBlessingsEnchantments.LACERATION.get(), attacker.getMainHandItem());
        if (level <= 0) return;
        level = Math.min(level, MixedBlessingsEnchantments.LACERATION.get().getMaxLevel());
        // Retain the event until dispatch finishes, including any later LOWEST cancellation.
        PENDING.add(new PendingHit(event, attacker, CHANCE_PER_LEVEL * level, level - 1, 1F, false));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        List<PendingHit> hits = List.copyOf(PENDING);
        PENDING.clear();
        for (PendingHit hit : hits) {
            LivingDamageEvent damage = hit.event;
            LivingEntity victim = damage.getEntity();
            if (damage.isCanceled() || !Float.isFinite(damage.getAmount()) || damage.getAmount() <= 0F
                    || victim.isRemoved() || !BleedingWounds.canDrain(victim)) continue;
            if (victim.hasEffect(MixedBlessingsEffects.BLEEDING.get())) continue;
            if (victim.getRandom().nextFloat() >= hit.chance) continue;

            int amplifier = hit.amplifier;
            int duration = DURATION_BASE_TICKS + amplifier * DURATION_PER_LEVEL_TICKS;
            // Hand the landed damage to NML so Bleeding sizes the wound from this hit.
            EffectApplyContext.withDamage(damage.getAmount() * hit.depthScale, () -> victim.addEffect(
                    new MobEffectInstance(MixedBlessingsEffects.BLEEDING.get(), duration, amplifier), hit.attacker));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    private record PendingHit(LivingDamageEvent event, LivingEntity attacker, float chance, int amplifier,
            float depthScale, boolean cutlass) {}
}
