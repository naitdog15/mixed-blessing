package com.temog.notminelegacy.mixedblessings.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Soft hook for Contraband's Plunderer's Cutlass. Deliberately has no compile-time reference to Contraband:
 * the cutlass is matched by registry id and a backstab is read from the marker Contraband's own CutlassEvents
 * writes to the attacker on the tick a backstab lands, so nothing here loads without Contraband.
 */
public final class ContrabandCutlass {
    private static final ResourceLocation CUTLASS_ID = new ResourceLocation("contraband", "plunderer_cutlass");
    /** Persistent-data key set by Contraband's CutlassEvents to the game time of the last backstab. */
    private static final String BACKSTAB_KEY = "ctb_backstab_tick";
    private static Boolean loaded;

    private ContrabandCutlass() {}

    private static boolean loaded() {
        if (loaded == null) loaded = ModList.get() != null && ModList.get().isLoaded("contraband");
        return loaded;
    }

    public static boolean isCutlass(ItemStack stack) {
        return loaded() && CUTLASS_ID.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    /** True when the hit being resolved this tick was a Contraband cutlass backstab by {@code attacker}. */
    public static boolean isBackstabThisTick(LivingEntity attacker) {
        var data = attacker.getPersistentData();
        return data.contains(BACKSTAB_KEY) && data.getLong(BACKSTAB_KEY) == attacker.level().getGameTime();
    }
}
