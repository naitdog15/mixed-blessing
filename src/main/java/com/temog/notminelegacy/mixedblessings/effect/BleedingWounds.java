package com.temog.notminelegacy.mixedblessings.effect;

import java.util.Map;
import java.util.WeakHashMap;

import com.temog.notminelegacy.effect.EffectApplyContext;
import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.network.BleedingFloorPacket;
import com.temog.notminelegacy.mixedblessings.network.BleedingNetwork;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side wound-floor bookkeeping for Bleeding. Absolute HP survives relog and max-health
 * increases; a decrease permanently clamps the floor to the new maximum. Multiple sources share
 * one floor and vanilla's duration/amplifier merging, including hidden weaker effects.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BleedingWounds {

    private static final String KEY = "mixedblessings_bleed_floor";
    public static final float DRAIN_HP = 0.5F;
    private static final float DEEPEST_FRACTION = 0.9F;
    /** Lowest fraction of max health a wound can reach, per amplifier (I, II, III). Tuning default. */
    private static final float[] SHALLOW_LIMIT = { 0.70F, 0.40F, 0.10F };
    /** Bleeding can never take the last heart: a killing blow still needs a real hit. */
    private static final float MIN_FLOOR_HP = 2.0F;
    /** Share of the applying hit's damage that becomes wound depth, per amplifier (25 / 50 / 75%). */
    private static final float[] DEPTH_SHARE = { 0.25F, 0.50F, 0.75F };
    /** Damage multiplier on the part of a hit that lands on bleeding hearts, per amplifier. */
    private static final float[] WOUND_DAMAGE_MULT = { 1.15F, 1.35F, 1.50F };
    private static final Map<ServerPlayer, BleedingFloorPacket> LAST_SENT = new WeakHashMap<>();

    private BleedingWounds() {}

    /** Stored floor in HP, or -1 when missing or invalid. Does not create a wound. */
    public static float getFloor(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        float floor = data.contains(KEY, Tag.TAG_ANY_NUMERIC) ? data.getFloat(KEY) : -1F;
        float max = entity.getMaxHealth();
        if (!Float.isFinite(floor) || floor <= 0F || !Float.isFinite(max) || max <= 0F) return -1F;
        return Math.min(max, Math.max(Math.min(MIN_FLOOR_HP, max), floor));
    }

    /** Floors sit on whole hearts (2 HP) so the wounded/healthy boundary never splits a heart on screen. */
    private static float snap(float hp) {
        return Math.round(hp / 2F) * 2F;
    }

    /** Roll a floor for this amplifier, snapped to a whole heart and clamped to the health pool. */
    static float roll(LivingEntity entity, int amplifier) {
        float lo = SHALLOW_LIMIT[Math.max(0, Math.min(amplifier, SHALLOW_LIMIT.length - 1))];
        float fraction = lo + entity.getRandom().nextFloat() * (DEEPEST_FRACTION - lo);
        float max = entity.getMaxHealth();
        float floor = snap(max * fraction);
        return Math.min(max, Math.max(MIN_FLOOR_HP, floor));
    }

    /**
     * Floor for a hit that applied Bleeding: the victim's health minus a share of that hit's damage,
     * but never deeper than the level's normal limit, so one hit cannot wound the whole bar.
     */
    static float rollFromDamage(LivingEntity entity, int amplifier, float damage) {
        int i = Math.max(0, Math.min(amplifier, SHALLOW_LIMIT.length - 1));
        float max = entity.getMaxHealth();
        float limit = Math.min(max, Math.max(MIN_FLOOR_HP, snap(max * SHALLOW_LIMIT[i])));
        float floor = snap(entity.getHealth() - damage * DEPTH_SHARE[i]);
        return Math.min(max, Math.max(limit, floor));
    }

    /** Invulnerability pauses drain; undead and bosses have no additional blanket immunity. */
    public static boolean canDrain(LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator() && !entity.isInvulnerable()
                && !entity.isInvulnerableTo(entity.damageSources().generic())
                && (!(entity instanceof Player player) || !player.getAbilities().instabuild);
    }

    static void drain(LivingEntity entity) {
        float floor = reconcile(entity);
        if (floor < 0F || !canDrain(entity)) return;
        float health = entity.getHealth();
        // setHealth clamps to max HP; avoid an oversized drain while another mod leaves HP above max.
        if (!Float.isFinite(health) || health <= floor || health > entity.getMaxHealth()) return;
        // Deliberately nonlethal health loss: bypass absorption, armour, combat/death hooks and
        // i-frames, with no hurt flash or knockback. The positive floor prevents a bleed death.
        entity.setHealth(Math.max(floor, health - DRAIN_HP));
    }

    private static void setFloor(LivingEntity entity, float floor) {
        float max = entity.getMaxHealth();
        if (!Float.isFinite(floor) || floor <= 0F || !Float.isFinite(max) || max <= 0F) {
            clear(entity);
            return;
        }
        entity.getPersistentData().putFloat(KEY, Math.min(max, Math.max(Math.min(MIN_FLOOR_HP, max), snap(floor))));
    }

    private static void clear(LivingEntity entity) {
        entity.getPersistentData().remove(KEY);
    }

    /** Read actual state, rather than predicting the result of cancellable removal events. */
    private static float reconcile(LivingEntity entity) {
        MobEffectInstance inst = entity.getEffect(MixedBlessingsEffects.BLEEDING.get());
        float max = entity.getMaxHealth();
        if (!entity.isAlive() || inst == null || inst.getDuration() == 0
                || !Float.isFinite(max) || max <= 0F) {
            clear(entity);
            return -1F;
        }
        float floor = getFloor(entity);
        if (floor < 0F) floor = roll(entity, inst.getAmplifier());
        setFloor(entity, floor);
        return floor;
    }

    private static void sync(ServerPlayer player, boolean force) {
        float floor = reconcile(player);
        MobEffectInstance inst = player.getEffect(MixedBlessingsEffects.BLEEDING.get());
        BleedingFloorPacket pkt = new BleedingFloorPacket(player.getId(),
                player.level().dimension().location(), floor, floor < 0F ? -1 : inst.getAmplifier());
        if (force || !pkt.equals(LAST_SENT.get(player))) {
            BleedingNetwork.sendTo(player, pkt);
            LAST_SENT.put(player, pkt);
        }
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        if (event.getEffectInstance().getEffect() != MixedBlessingsEffects.BLEEDING.get()) return;
        float max = entity.getMaxHealth();
        if (!entity.isAlive() || !Float.isFinite(max) || max <= 0F) {
            clear(entity);
            return;
        }

        // Added runs before vanilla merges the instance. A fresh application must ignore stale NBT.
        MobEffectInstance old = event.getOldEffectInstance();
        float current = old == null || old.getDuration() == 0 ? -1F : getFloor(entity);
        int amplifier = event.getEffectInstance().getAmplifier();
        // NML context: a hit that supplied its damage sets the depth; anything else keeps the random roll.
        float damage = EffectApplyContext.currentDamage();
        float rolled = damage >= 0F ? rollFromDamage(entity, amplifier, damage) : roll(entity, amplifier);
        setFloor(entity, current < 0F ? rolled : Math.min(current, rolled));
        // Sync the merged amplifier on the next server tick, even if the floor did not change.
    }

    /**
     * Damage that lands on bleeding hearts (health above the floor) is amplified; the part that lands
     * on healthy hearts is not. Runs on the post-absorption amount, i.e. real health loss.
     */
    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        MobEffectInstance inst = victim.getEffect(MixedBlessingsEffects.BLEEDING.get());
        float amount = event.getAmount();
        if (inst == null || !Float.isFinite(amount) || amount <= 0F) return;
        float zone = victim.getHealth() - getFloor(victim);
        if (getFloor(victim) < 0F || zone <= 0F) return;
        float mult = WOUND_DAMAGE_MULT[Math.max(0, Math.min(inst.getAmplifier(), WOUND_DAMAGE_MULT.length - 1))];
        // w raw damage exhausts the wounded zone after being multiplied; the rest hits healthy hearts 1:1.
        float w = Math.min(amount, zone / mult);
        event.setAmount(w * mult + (amount - w));
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        if (entity instanceof ServerPlayer player) {
            sync(player, false);
        } else if (entity.getPersistentData().contains(KEY)
                || entity.hasEffect(MixedBlessingsEffects.BLEEDING.get())) {
            reconcile(entity);
        }
    }

    @SubscribeEvent
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof LivingEntity entity) {
            reconcile(entity);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getEntity().level().isClientSide) return;
        clear(event.getEntity());
        if (!event.isWasDeath()) {
            float floor = getFloor(event.getOriginal());
            if (floor >= 0F) setFloor(event.getEntity(), floor);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, true);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, true);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player);
            LAST_SENT.remove(player);
        }
    }
}
