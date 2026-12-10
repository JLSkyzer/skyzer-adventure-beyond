package fr.eriniumgroup.skyzer.space.suit;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;

/** Ne compte que portée en armure ordinaire, où elle ne protège pas du vide. */
public final class FusionArmorMaterial implements ArmorMaterial {

    public static final FusionArmorMaterial INSTANCE = new FusionArmorMaterial();

    private FusionArmorMaterial() {}

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return 40 * switch (type) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
        };
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET, BOOTS -> 3;
            case CHESTPLATE -> 8;
            case LEGGINGS -> 6;
        };
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(ForgeRegistries.ITEMS.getValue(fr.eriniumgroup.skyzer.SkyzerBeyond.id("stellar_alloy_ingot")));
    }

    @Override
    public String getName() {
        return "skyzer_beyond:fusion_suit";
    }

    @Override
    public float getToughness() {
        return 3f;
    }

    @Override
    public float getKnockbackResistance() {
        return 0.1f;
    }
}
