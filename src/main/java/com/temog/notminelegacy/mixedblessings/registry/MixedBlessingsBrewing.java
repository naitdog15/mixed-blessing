package com.temog.notminelegacy.mixedblessings.registry;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.crafting.StrictNBTIngredient;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

public final class MixedBlessingsBrewing {
    private MixedBlessingsBrewing() {}

    /** Container items brewing can carry a potion in, for the redstone duration-extension step. */
    private static final Item[] POTION_CONTAINERS = { Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION };

    public static void registerBrewingRecipes(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            BrewingRecipeRegistry.addRecipe(
                    StrictNBTIngredient.of(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.AWKWARD)),
                    Ingredient.of(Items.AMETHYST_SHARD),
                    PotionUtils.setPotion(new ItemStack(Items.POTION), MixedBlessingsPotions.MASQUERADE.get()));

            BrewingRecipeRegistry.addRecipe(
                    StrictNBTIngredient.of(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.AWKWARD)),
                    Ingredient.of(Items.CHORUS_FRUIT),
                    PotionUtils.setPotion(new ItemStack(Items.POTION), MixedBlessingsPotions.VERTIGO.get()));

            BrewingRecipeRegistry.addRecipe(
                    StrictNBTIngredient.of(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.AWKWARD)),
                    Ingredient.of(Items.PACKED_ICE),
                    PotionUtils.setPotion(new ItemStack(Items.POTION), MixedBlessingsPotions.FREEZING.get()));

            for (Item container : POTION_CONTAINERS) {
                addRedstoneExtension(container, MixedBlessingsPotions.MASQUERADE.get(), MixedBlessingsPotions.LONG_MASQUERADE.get());
                addRedstoneExtension(container, MixedBlessingsPotions.VERTIGO.get(), MixedBlessingsPotions.LONG_VERTIGO.get());
                addRedstoneExtension(container, MixedBlessingsPotions.FREEZING.get(), MixedBlessingsPotions.LONG_FREEZING.get());
            }
        });
    }

    private static void addRedstoneExtension(Item container, Potion base, Potion extended) {
        BrewingRecipeRegistry.addRecipe(
                StrictNBTIngredient.of(PotionUtils.setPotion(new ItemStack(container), base)),
                Ingredient.of(Items.REDSTONE),
                PotionUtils.setPotion(new ItemStack(container), extended));
    }
}
