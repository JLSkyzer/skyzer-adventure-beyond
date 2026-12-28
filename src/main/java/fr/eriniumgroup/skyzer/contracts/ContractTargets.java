package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.HarvestWay;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.core.text.PlaceNames;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.ForgeSpawnEggItem;

/** Nom traduit et icône d'une cible de Contrat. */
public final class ContractTargets {

    private ContractTargets() {}

    public static MutableComponent name(TargetKind kind, String target) {
        ResourceLocation id = ResourceLocation.tryParse(target);
        if (id == null) {
            return Component.literal("?");
        }
        return switch (kind) {
            case ITEM -> Component.translatable(BuiltInRegistries.ITEM.get(id).getDescriptionId());
            case ENTITY -> Component.translatable(BuiltInRegistries.ENTITY_TYPE.get(id).getDescriptionId());
            case BIOME -> Component.translatableWithFallback(Util.makeDescriptionId("biome", id), PlaceNames.pretty(id));
            case DIMENSION -> PlaceNames.dimension(id);
            case STRUCTURE -> PlaceNames.structure(id);
        };
    }

    /** « Récolter : Lingot de fer » et ses variantes. */
    public static MutableComponent label(Contract c) {
        String verb = c.type == ContractType.HARVEST ? HarvestWay.verb(c.ways) : c.type.id();
        return Component.translatable("skyzer_beyond.contracts.label." + verb, name(c.kind, c.target));
    }

    public static ItemStack icon(Contract c) {
        ResourceLocation id = ResourceLocation.tryParse(c.target);
        Item item = switch (c.kind) {
            case ITEM -> id == null ? Items.BOOK : BuiltInRegistries.ITEM.get(id);
            case ENTITY -> {
                EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.get(id);
                Item egg = type == null ? null : ForgeSpawnEggItem.fromEntityType(type);
                yield egg == null ? Items.IRON_SWORD : egg;
            }
            case BIOME -> Items.OAK_SAPLING;
            case DIMENSION -> Items.COMPASS;
            case STRUCTURE -> Items.FILLED_MAP;
        };
        return new ItemStack(item == Items.AIR ? Items.BOOK : item);
    }
}
