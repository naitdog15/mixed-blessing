package com.temog.notminelegacy.mixedblessings.effect;

import com.mojang.logging.LogUtils;
import com.temog.notminelegacy.mixedblessings.MixedBlessings;

import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

/**
 * Heightened Senses grants the Forest Dasher's movement and attack attribute numbers while its
 * client and server handlers provide the sensory components. This is deliberately attribute
 * parity only: vanilla mechanics which compare effect identity still see neither Speed nor
 * Weakness.
 *
 * <p>The two permanent-modifier UUIDs are source constants. Generating them at runtime would
 * orphan the previous session's modifiers in saved entity data, and the non-uniform amplifier
 * curves require dispatching by those UUIDs because {@link #getAttributeModifierValue} receives
 * no attribute key.</p>
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class HeightenedSensesEffect extends MobEffect {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int EFFECT_COLOR = 0x6FE3C0;
    private static final ResourceLocation EFFECT_ID =
            new ResourceLocation(MixedBlessings.MODID, "heightened_senses");

    private static final UUID SPEED_MODIFIER_UUID =
            UUID.fromString("9703cbc6-fb1d-4768-8a6d-c1285f4f2329");
    private static final UUID ATTACK_DAMAGE_MODIFIER_UUID =
            UUID.fromString("bd3e508e-6fe7-4307-bfc7-0ca86e2eeb3c");

    public HeightenedSensesEffect() {
        super(MobEffectCategory.NEUTRAL, EFFECT_COLOR);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, SPEED_MODIFIER_UUID.toString(),
                0.2D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE_MODIFIER_UUID.toString(),
                -4.0D, AttributeModifier.Operation.ADDITION);
    }

    @Override
    public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) {
        if (SPEED_MODIFIER_UUID.equals(modifier.getId())) {
            return 0.2D * (amplifier + 2);
        }
        if (ATTACK_DAMAGE_MODIFIER_UUID.equals(modifier.getId())) {
            return -4.0D * (amplifier + 1);
        }
        return super.getAttributeModifierValue(amplifier, modifier);
    }

    /**
     * BuildingBridges' generated-swirl lookup intentionally rejects ambiguous effect colours.
     * Audit after registries have frozen so a future collision cannot silently disable the
     * Forest Dasher substitution path.
     */
    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            List<ResourceLocation> collisions = ForgeRegistries.MOB_EFFECTS.getValues().stream()
                    .filter(effect -> effect.getColor() == EFFECT_COLOR)
                    .map(ForgeRegistries.MOB_EFFECTS::getKey)
                    .filter(id -> id != null && !EFFECT_ID.equals(id))
                    .toList();

            if (!collisions.isEmpty()) {
                LOGGER.error("[MixedBlessings] Heightened Senses colour #{}, also used by {}; "
                                + "generated effect-swirl lookup will reject the ambiguous colour",
                        Integer.toHexString(EFFECT_COLOR).toUpperCase(), collisions);
            }
        });
    }
}
