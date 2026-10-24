package com.temog.notminelegacy.mixedblessings.enchantment;

import com.temog.notminelegacy.mixedblessings.compat.ContrabandCutlass;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Laceration — weapon enchantment that can open a Bleeding wound on a struck target. Applies to
 * the same items as Sharpness (WEAPON category plus axes). Proc logic lives in
 * {@link LacerationHandler}.
 */
public class LacerationEnchantment extends Enchantment {

    public LacerationEnchantment() {
        super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[] { EquipmentSlot.MAINHAND });
    }

    @Override
    public int getMaxLevel() {
        return 3;
    }

    @Override
    public int getMinCost(int level) {
        return 5 + (level - 1) * 8;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 20;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return !ContrabandCutlass.isCutlass(stack) && (stack.getItem() instanceof AxeItem || super.canApplyAtEnchantingTable(stack));
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        // Contraband's cutlass bleeds on its own; it never takes Laceration, so the two cannot stack.
        return !ContrabandCutlass.isCutlass(stack) && (stack.getItem() instanceof AxeItem || super.canEnchant(stack));
    }
}
