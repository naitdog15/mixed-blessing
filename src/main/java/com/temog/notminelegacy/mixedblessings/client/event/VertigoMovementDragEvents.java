package com.temog.notminelegacy.mixedblessings.client.event;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Vertigo (SE-02) movement drag: while afflicted, releasing a movement key doesn't stop that
 * axis of motion immediately — the impulse "slides" on for a bit, as if the key were still held.
 * The drag length is a percentage of how long the key was actually held, so a quick tap barely
 * slides while a long hold drags much further; higher amplifier raises both the percentage and
 * the drag cap. Camera sway/roll lives in {@link VertigoCameraEvents}; this only touches
 * {@link Input#forwardImpulse}/{@link Input#leftImpulse} for the local player, once per tick,
 * right after vanilla computes them from live key state and before they're consumed by
 * {@code LocalPlayer.aiStep()} / {@code travel()} — same hook vanilla's own tutorial input
 * listener uses (see {@code LocalPlayer.aiStep()}: {@code input.tick(...)} then
 * {@code ForgeHooksClient.onMovementInputUpdate(...)} fires this event before anything else
 * reads the impulse).
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VertigoMovementDragEvents {

    private VertigoMovementDragEvents() {}

    /** Drag length as a fraction of hold duration at amplifier 0 (100%: a 1s hold drags ~1s longer). */
    private static final float BASE_DRAG_PERCENT = 1.0f;
    private static final float DRAG_PERCENT_PER_AMPLIFIER = 0.5f;

    /** Hard ceiling on drag length so a very long hold doesn't slide forever. */
    private static final int BASE_MAX_DRAG_TICKS = 80;
    private static final int MAX_DRAG_TICKS_PER_AMPLIFIER = 20;

    private static final AxisDragState forwardAxis = new AxisDragState();
    private static final AxisDragState strafeAxis = new AxisDragState();

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getEntity() != player) return;

        MobEffectInstance inst = player.getEffect(MixedBlessingsEffects.VERTIGO.get());
        if (inst == null) {
            forwardAxis.reset();
            strafeAxis.reset();
            return;
        }

        Input input = event.getInput();
        int amplifier = inst.getAmplifier();
        float dragged = forwardAxis.apply(input.forwardImpulse, amplifier);
        input.forwardImpulse = dragged;
        float draggedStrafe = strafeAxis.apply(input.leftImpulse, amplifier);
        input.leftImpulse = draggedStrafe;
    }

    /** Tracks hold duration and any in-flight post-release drag for one movement axis. */
    private static final class AxisDragState {
        private int sign;
        private int heldTicks;
        private float heldImpulse;
        private int dragRemaining;
        private boolean wasHeld;

        float apply(float rawImpulse, int amplifier) {
            int newSign = Float.compare(rawImpulse, 0f);
            boolean isHeld = newSign != 0;

            if (isHeld) {
                if (newSign != sign) heldTicks = 0;
                heldTicks++;
                sign = newSign;
                heldImpulse = rawImpulse;
                dragRemaining = 0;
                wasHeld = true;
                return rawImpulse;
            }

            if (wasHeld) {
                wasHeld = false;
                float percent = BASE_DRAG_PERCENT + DRAG_PERCENT_PER_AMPLIFIER * amplifier;
                int maxDragTicks = BASE_MAX_DRAG_TICKS + MAX_DRAG_TICKS_PER_AMPLIFIER * amplifier;
                dragRemaining = (int) Math.round(Math.min(maxDragTicks, heldTicks * percent));
                heldTicks = 0;
            }

            if (dragRemaining > 0) {
                dragRemaining--;
                return heldImpulse;
            }

            sign = 0;
            return rawImpulse;
        }

        void reset() {
            sign = 0;
            heldTicks = 0;
            heldImpulse = 0f;
            dragRemaining = 0;
            wasHeld = false;
        }
    }
}
