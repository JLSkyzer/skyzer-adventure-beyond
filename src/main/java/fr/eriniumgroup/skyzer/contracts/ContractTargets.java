package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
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
            // les dimensions et les structures n'ont pas de traduction standard : l'identifiant mis au propre
            case BIOME -> place("biome", id);
            case DIMENSION -> place("dimension", id);
            case STRUCTURE -> place("structure", id);
        };
    }

    private static MutableComponent place(String prefix, ResourceLocation id) {
        String pretty = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace('_', ' ');
        if (!pretty.isEmpty()) {
            pretty = Character.toUpperCase(pretty.charAt(0)) + pretty.substring(1);
        }
        return Component.translatableWithFallback(prefix + "." + id.getNamespace() + "." + id.getPath(), pretty);
    }

    /** « Récolter : Lingot de fer » et ses variantes. */
    public static MutableComponent label(Contract c) {
        return Component.translatable("skyzer_beyond.contracts.label." + c.type.id(), name(c.kind, c.target));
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
