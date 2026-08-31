package com.temog.notminelegacy.mixedblessings.client.event;

import com.mojang.logging.LogUtils;
import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Owns Heightened Senses' single post-processing slot by pointer identity. The resource name is
 * not an ownership token: another system may load the same chain, and shutting it down would
 * still destroy foreign state. A non-null foreign chain is therefore always yielded to.
 *
 * <p>F3+T closes custom chains in {@link GameRenderer}'s shader reload listener; the reload
 * generation permits one repair attempt after that listener completes. F4 changes only
 * GameRenderer's private activation flag while leaving the pointer intact, so an F4 suspension
 * is treated as intentional and is not fought. The post chain runs before the HUD, leaving HUD
 * pixels crisp by design.</p>
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class HeightenedSensesShaderEvents {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation SHADER_CHAIN =
            new ResourceLocation(MixedBlessings.MODID, "shaders/post/heightened_senses.json");

    @Nullable
    private static PostChain ownedChain;
    private static boolean wasActive;
    private static boolean reloadPending;
    private static boolean yieldedToForeign;
    private static int loadGeneration;
    private static int attemptedGeneration = -1;

    private HeightenedSensesShaderEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        GameRenderer renderer = minecraft.gameRenderer;
        LocalPlayer player = minecraft.player;
        boolean active = player != null
                && player.hasEffect(MixedBlessingsEffects.HEIGHTENED_SENSES.get());

        if (reloadPending) {
            reloadPending = false;
            ownedChain = null;
            advanceGeneration();
        }

        if (!active) {
            if (ownedChain != null && renderer.currentEffect() == ownedChain) {
                renderer.shutdownEffect();
            }
            ownedChain = null;
            wasActive = false;
            yieldedToForeign = false;
            return;
        }

        if (!wasActive) {
            wasActive = true;
            advanceGeneration();
        }

        PostChain current = renderer.currentEffect();
        if (ownedChain != null) {
            if (current == ownedChain) {
                return;
            }

            // The slot was replaced or closed without our participation. Drop the stale pointer;
            // never shut down whatever now occupies it.
            ownedChain = null;
            advanceGeneration();
        }

        if (current != null) {
            yieldedToForeign = true;
            return;
        }

        if (yieldedToForeign) {
            // A foreign owner has voluntarily freed the slot. Treat that transition as a new
            // availability generation so one guarded load is possible while the effect remains.
            yieldedToForeign = false;
            advanceGeneration();
        }

        if (attemptedGeneration == loadGeneration) {
            return;
        }
        attemptedGeneration = loadGeneration;

        renderer.loadEffect(SHADER_CHAIN);
        PostChain loaded = renderer.currentEffect();
        if (loaded == null) {
            // GameRenderer already logged the parse/link exception. This one contextual message
            // is emitted once for the generation; no retry occurs until activation/reload/slot
            // ownership changes, avoiding a per-tick resource and log storm.
            LOGGER.error("[MixedBlessings] Heightened Senses shader failed to load; "
                    + "suspending retries for this lifecycle generation");
            return;
        }

        // Capture immediately after loadEffect. All later ownership decisions use this object
        // identity, never the chain's resource name.
        ownedChain = loaded;
    }

    private static void advanceGeneration() {
        ++loadGeneration;
        if (loadGeneration == Integer.MIN_VALUE) {
            loadGeneration = 0;
            attemptedGeneration = -1;
        }
    }

    /**
     * Registered on the mod bus so reload completion can open exactly one F3+T repair generation;
     * the actual load remains on the next client tick, after resource application has settled.
     */
    @Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ReloadRegistration {

        private ReloadRegistration() {}

        @SubscribeEvent
        public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener(
                    (ResourceManagerReloadListener) resourceManager -> reloadPending = true);
        }
    }
}
