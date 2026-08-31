package com.temog.notminelegacy.mixedblessings.client;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.effect.HeightenedSensesSensePredicate;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Per-tick client cache for Heightened Senses outlines. Minecraft asks whether an entity should
 * glow from more than one renderer in a frame, so all range, displacement and occlusion work is
 * performed once here and the mixin is reduced to an O(1) integer-set lookup.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class HeightenedSensesClientState {

    private static final IntSet SENSED_ENTITY_IDS = new IntOpenHashSet();

    private HeightenedSensesClientState() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        SENSED_ENTITY_IDS.clear();
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null
                || !player.hasEffect(MixedBlessingsEffects.HEIGHTENED_SENSES.get())) {
            return;
        }

        for (Entity candidate : level.getEntities(player,
                player.getBoundingBox().inflate(HeightenedSensesSensePredicate.SENSE_RADIUS),
                Entity::isAlive)) {
            if (HeightenedSensesSensePredicate.isMovingWithinRange(player, candidate)
                    && !player.hasLineOfSight(candidate)) {
                SENSED_ENTITY_IDS.add(candidate.getId());
            }
        }
    }

    public static boolean isSensed(int entityId) {
        return SENSED_ENTITY_IDS.contains(entityId);
    }
}
