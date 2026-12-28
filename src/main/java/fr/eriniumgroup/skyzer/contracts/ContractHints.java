package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.HarvestWay;
import fr.eriniumgroup.skyzer.core.text.PlaceNames;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Ce qui compte pour un Contrat, et où aller : une ligne et une icône sur sa fiche. */
public final class ContractHints {

    private ContractHints() {}

    public static Component how(Contract c) {
        if (c.type != ContractType.HARVEST || c.ways.isEmpty()) {
            return Texts.tr("contracts.how." + c.type.id());
        }
        String verb = HarvestWay.verb(c.ways);
        if (!verb.equals("harvest") && c.ways.size() == 1) {
            return Texts.tr("contracts.how." + verb);
        }
        MutableComponent list = Component.empty();
        int i = 0;
        for (HarvestWay w : HarvestWay.values()) {
            if (c.ways.contains(w)) {
                list.append(i++ == 0 ? "" : ", ").append(Texts.tr("contracts.way." + w.id()));
            }
        }
        return Texts.tr("contracts.how.ways", list);
    }

    public static ItemStack icon(Contract c) {
        Item item = switch (c.type) {
            case DELIVERY -> Items.CHEST;
            case HUNT -> Items.IRON_SWORD;
            case EXPLORE -> Items.COMPASS;
            case HARVEST -> c.ways.contains(HarvestWay.CROP) ? Items.WHEAT
                    : c.ways.contains(HarvestWay.FISHING) && !c.ways.contains(HarvestWay.MOB) ? Items.FISHING_ROD
                    : switch (HarvestWay.verb(c.ways)) {
                        case "craft" -> Items.CRAFTING_TABLE;
                        case "cook" -> Items.FURNACE;
                        default -> Items.IRON_SWORD;
                    };
        };
        return new ItemStack(item);
    }

    /** Dimensions où se trouve la cible ; {@code null} si elle n'est pas un lieu ou une bête connus. */
    public static Component where(Contract c) {
        List<String> dimensions = c.type == ContractType.HUNT || c.type == ContractType.EXPLORE
                ? ContractPoolCache.pools().where().getOrDefault(c.target, List.of()) : List.of();
        if (dimensions.isEmpty()) {
            return null;
        }
        MutableComponent out = Component.empty();
        for (int i = 0; i < dimensions.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(dimensions.get(i));
            if (id != null) {
                out.append(i == 0 ? "" : ", ").append(PlaceNames.dimension(id));
            }
        }
        return out;
    }
}
