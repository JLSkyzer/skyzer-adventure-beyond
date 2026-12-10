package fr.eriniumgroup.skyzer.space;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Interrupteur et tags communs de l'espace (M16). Coupé par défaut : tant qu'il l'est, les mixins laissent Ad Astra
 * intact (la combinaison portée en armure protège comme avant), l'onglet n'existe pas et rien ne s'obtient.
 */
public final class Space {

    public static final TagKey<Item> SUITS = adAstra("space_suit_items");
    public static final TagKey<Item> HEAT_ARMOR = adAstra("heat_resistant_armor");
    public static final TagKey<Item> FREEZE_ARMOR = adAstra("freeze_resistant_armor");
    public static final TagKey<Item> FUSION_SUIT = ItemTags.create(SkyzerBeyond.id("fusion_suit_items"));

    /** Valeur reçue du serveur (la configuration COMMON d'un serveur dédié n'est pas synchronisée par Forge). */
    public static volatile boolean clientActive;

    private Space() {}

    public static boolean active(Level level) {
        return level != null && level.isClientSide ? clientActive : WorldFlags.enabled(WorldFlags.SPACE);
    }

    private static TagKey<Item> adAstra(String path) {
        return ItemTags.create(new ResourceLocation("ad_astra", path));
    }
}
