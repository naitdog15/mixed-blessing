package com.temog.notminelegacy.mixedblessings.client.event;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Masquerade (SE-01): the viewing player hitting a disguised entity (fist or weapon/tool) reveals
 * its true form immediately — see {@link MasqueradeClientState#revealEntity}. The collision-touch
 * half of this behaviour is handled per-tick in {@link MasqueradeClientState#tick()} instead,
 * since there's no dedicated "entity touched" event to hook.
 *
 * <p>{@code AttackEntityEvent} fires inside the shared (client-and-server) {@code
 * Player.attack(Entity)} method, so a single real attack posts it once from the attacking
 * client's own local call AND once more from the server's authoritative call. {@code Dist.CLIENT}
 * on this class means Forge never registers it at all on a dedicated server — this handler simply
 * does not exist there. The {@code event.getEntity() == Minecraft.getInstance().player} check
 * additionally filters out the distinct integrated-server-side firing that also happens in
 * singleplayer (same process, but a different {@code ServerPlayer} object), leaving exactly one
 * reveal per real attack in every case: dedicated server (never runs), singleplayer (filtered to
 * the one client-side firing), and multiplayer client (fires only for the local player's own
 * attacks — a remote player's attack is never reflected locally as a call to their entity's own
 * {@code attack()} method, so this handler is never mistakenly triggered by someone else's swing).
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MasqueradeRevealEvents {

    private MasqueradeRevealEvents() {}

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getEntity() != mc.player) return;
        if (!mc.player.hasEffect(MixedBlessingsEffects.MASQUERADE.get())) return;
        if (!(event.getTarget() instanceof LivingEntity target)) return;

        ClientLevel level = mc.level;
        if (level == null) return;
        MasqueradeClientState.revealEntity(target, level);
    }
}
