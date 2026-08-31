package com.temog.notminelegacy.mixedblessings.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Masquerade Aspect — a weapon enchantment that, on melee hit, applies Masquerade to the
 * struck target. The application logic lives in {@link MasqueradeAspectHandler}; this class
 * only declares the enchantment's static properties (category, cost, level cap).
 */
public class MasqueradeAspectEnchantment extends Enchantment {

    public MasqueradeAspectEnchantment() {
        super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[] { EquipmentSlot.MAINHAND });
    }

    @Override
    public int getMaxLevel() {
        return 2;
    }

    @Override
    public int getMinCost(int level) {
        return 10 + (level - 1) * 20;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 50;
    }
}
