package com.temog.notminelegacy.mixedblessings.client.masquerade;

import com.temog.notminelegacy.mixedblessings.compat.BuildingBridgesVariantCompat;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.HorseAccessor;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.LlamaAccessor;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.TropicalFishAccessor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraftforge.fml.ModList;

/**
 * Projects the <b>partner</b>'s distinguishing appearance data onto the standin dummy — the
 * traits that make two entities of the same {@link EntityType} actually look different (wool
 * color, collar color, coat/plumage variant, villager profession, name tag…). Sourced from the
 * partner, not the real entity, unlike {@link MasqueradeAnimationProjector}'s gear/pose/combat
 * state: this is identity (what the disguise looks like), not behaviour, so it follows the same
 * rule as the disguise's type itself.
 *
 * <p>Without this, every disguise defaults to whatever a freshly-{@code EntityType.create}d
 * instance starts with — e.g. a sheep disguise always renders white regardless of the partner's
 * actual wool color, since the dummy is a brand new entity that was never told otherwise.
 *
 * <p>{@link #visualSignature} is the read-only counterpart used by
 * {@link MasqueradeClientState}'s pairing logic: two entities that are the same type AND have
 * the same signature (e.g. two default white sheep) look visually identical even after a swap,
 * so pairing them is pointless — see {@code pairScore}/{@code countTypes}.
 */
final class MasqueradeVariantProjector {

    /**
     * Cached once at class-load — BuildingBridges is optional (see CLAUDE.md's "Inter-module
     * dependency rule"). This class NEVER imports {@code buildingbridges} itself; the only
     * reference lives in {@link BuildingBridgesVariantCompat}, a separate class that this one
     * only ever touches when this flag is true. Keeping the check and the import in different
     * classes is what actually protects against classload — a gate does nothing if it sits in
     * the same class as the import it's supposed to guard.
     */
    private static final boolean BUILDING_BRIDGES_LOADED = ModList.get().isLoaded("buildingbridges");

    private MasqueradeVariantProjector() {}

    static void projectVariant(LivingEntity partner, LivingEntity dummy) {
        dummy.setCustomName(partner.getCustomName());
        dummy.setCustomNameVisible(partner.isCustomNameVisible());

        if (partner instanceof Sheep partnerSheep && dummy instanceof Sheep dummySheep) {
            dummySheep.setColor(partnerSheep.getColor());
            dummySheep.setSheared(partnerSheep.isSheared());
        } else if (partner instanceof Wolf partnerWolf && dummy instanceof Wolf dummyWolf) {
            dummyWolf.setTame(partnerWolf.isTame());
            dummyWolf.setCollarColor(partnerWolf.getCollarColor());
        } else if (partner instanceof Cat partnerCat && dummy instanceof Cat dummyCat) {
            dummyCat.setVariant(partnerCat.getVariant());
            dummyCat.setTame(partnerCat.isTame());
            dummyCat.setCollarColor(partnerCat.getCollarColor());
        } else if (partner instanceof Fox partnerFox && dummy instanceof Fox dummyFox) {
            dummyFox.setVariant(partnerFox.getVariant());
        } else if (partner instanceof Panda partnerPanda && dummy instanceof Panda dummyPanda) {
            dummyPanda.setMainGene(partnerPanda.getMainGene());
            dummyPanda.setHiddenGene(partnerPanda.getHiddenGene());
        } else if (partner instanceof Parrot partnerParrot && dummy instanceof Parrot dummyParrot) {
            dummyParrot.setVariant(partnerParrot.getVariant());
        } else if (partner instanceof Rabbit partnerRabbit && dummy instanceof Rabbit dummyRabbit) {
            dummyRabbit.setVariant(partnerRabbit.getVariant());
        } else if (partner instanceof MushroomCow partnerMooshroom && dummy instanceof MushroomCow dummyMooshroom) {
            dummyMooshroom.setVariant(partnerMooshroom.getVariant());
        } else if (partner instanceof Axolotl partnerAxolotl && dummy instanceof Axolotl dummyAxolotl) {
            dummyAxolotl.setVariant(partnerAxolotl.getVariant());
        } else if (partner instanceof Horse partnerHorse && dummy instanceof Horse dummyHorse) {
            int packed = (partnerHorse.getVariant().getId() & 255)
                    | (partnerHorse.getMarkings().getId() << 8 & 0xFF00);
            ((HorseAccessor) (Object) dummyHorse).mixedblessings$invokeSetTypeVariant(packed);
        } else if (partner instanceof Llama partnerLlama && dummy instanceof Llama dummyLlama) {
            dummyLlama.setVariant(partnerLlama.getVariant());
            ((LlamaAccessor) (Object) dummyLlama).mixedblessings$invokeSetSwag(partnerLlama.getSwag());
        } else if (partner instanceof TropicalFish partnerFish && dummy instanceof TropicalFish dummyFish) {
            int packed = (partnerFish.getVariant().getPackedId() & 0xFFFF)
                    | ((partnerFish.getBaseColor().getId() & 255) << 16)
                    | ((partnerFish.getPatternColor().getId() & 255) << 24);
            ((TropicalFishAccessor) (Object) dummyFish).mixedblessings$invokeSetPackedVariant(packed);
        }

        // Villager + ZombieVillager both implement this — carries profession, biome type and
        // trade level in one call ("make sure the same job render is transferred").
        if (partner instanceof VillagerDataHolder partnerVillager
                && dummy instanceof VillagerDataHolder dummyVillager) {
            dummyVillager.setVillagerData(partnerVillager.getVillagerData());
        }

        // Quark herd texture / Vanilla Backport biome variant (Cow/Pig/Chicken): these aren't
        // simple NBT fields — BuildingBridges' VariantCombinerHelper computes them live from
        // world position (spatial herd hash) and persisted VB state, neither of which the dummy
        // has correctly (it sits at the REAL entity's position, not the partner's, and is a
        // brand new entity). Resolve the PARTNER's own true texture directly and force it onto
        // the dummy's id for this frame; BuildingBridges' own Cow/Pig/ChickenRendererMixin picks
        // it up automatically since the override lives inside VariantCombinerHelper itself.
        // Optional coupling: without BuildingBridges, the disguise simply renders whatever the
        // standin's own vanilla texture resolution would already produce — no crash, no other
        // Masquerade behaviour affected.
        if (BUILDING_BRIDGES_LOADED && (dummy instanceof Cow || dummy instanceof Pig || dummy instanceof Chicken)) {
            BuildingBridgesVariantCompat.projectHerdVariantTexture(partner, dummy);
        }
    }

    /**
     * A cheap, equatable summary of everything that makes this specific entity look different
     * from another entity of the same type: variant/color data, custom name, baby-ness. Two
     * entities with the same type AND the same signature would render identically even after
     * trading identities, so pairing them is a wasted swap.
     */
    static String visualSignature(LivingEntity e) {
        StringBuilder sb = new StringBuilder(64);
        sb.append(EntityType.getKey(e.getType()));
        sb.append(e.isBaby() ? ":baby" : ":adult");
        Component name = e.getCustomName();
        if (name != null) sb.append(":name=").append(name.getString());

        if (e instanceof Sheep sheep) {
            sb.append(":wool=").append(sheep.getColor()).append(sheep.isSheared() ? ":sheared" : "");
        } else if (e instanceof Wolf wolf) {
            sb.append(":tame=").append(wolf.isTame());
            if (wolf.isTame()) sb.append(":collar=").append(wolf.getCollarColor());
        } else if (e instanceof Cat cat) {
            sb.append(":variant=").append(cat.getVariant());
            sb.append(":tame=").append(cat.isTame());
            if (cat.isTame()) sb.append(":collar=").append(cat.getCollarColor());
        } else if (e instanceof Fox fox) {
            sb.append(":variant=").append(fox.getVariant());
        } else if (e instanceof Panda panda) {
            sb.append(":gene=").append(panda.getMainGene()).append('/').append(panda.getHiddenGene());
        } else if (e instanceof Parrot parrot) {
            sb.append(":variant=").append(parrot.getVariant());
        } else if (e instanceof Rabbit rabbit) {
            sb.append(":variant=").append(rabbit.getVariant());
        } else if (e instanceof MushroomCow mooshroom) {
            sb.append(":variant=").append(mooshroom.getVariant());
        } else if (e instanceof Axolotl axolotl) {
            sb.append(":variant=").append(axolotl.getVariant());
        } else if (e instanceof Horse horse) {
            sb.append(":variant=").append(horse.getVariant()).append('/').append(horse.getMarkings());
        } else if (e instanceof Llama llama) {
            sb.append(":variant=").append(llama.getVariant()).append(":swag=").append(llama.getSwag());
        } else if (e instanceof TropicalFish fish) {
            sb.append(":pattern=").append(fish.getVariant())
                    .append(":base=").append(fish.getBaseColor())
                    .append(":accent=").append(fish.getPatternColor());
        }

        if (e instanceof VillagerDataHolder villager) {
            sb.append(":villager=").append(villager.getVillagerData());
        }

        return sb.toString();
    }
}
