package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Exceptions aux droits d'un Domaine (E5.4), réglables par datapack. */
public final class DomainTags {

    /** Blocs ouverts à tous : table de craft, cloche, présentoirs, Waystones. */
    public static final TagKey<Block> ALWAYS_INTERACT = TagKey.create(Registries.BLOCK, SkyzerBeyond.id("domain/always_interact"));
    /** Blocs réservés à qui peut construire, même quand « interagir » est ouvert à tous. */
    public static final TagKey<Block> NEVER_INTERACT = TagKey.create(Registries.BLOCK, SkyzerBeyond.id("domain/never_interact"));
    /** Objets utilisables sur un bloc étranger : ils ne changent rien au terrain. */
    public static final TagKey<Item> ALWAYS_USE = TagKey.create(Registries.ITEM, SkyzerBeyond.id("domain/always_use"));
    /** Objets lancés ou utilisés en l'air qui demandent le droit « objets ». */
    public static final TagKey<Item> GUARDED_ITEMS = TagKey.create(Registries.ITEM, SkyzerBeyond.id("domain/guarded_items"));
    public static final TagKey<EntityType<?>> ENTITY_INTERACT = TagKey.create(Registries.ENTITY_TYPE, SkyzerBeyond.id("domain/always_interact"));
    /** Créatures qui touchent au terrain sans l'abîmer : villageois, moutons, renards. */
    public static final TagKey<EntityType<?>> MAY_GRIEF = TagKey.create(Registries.ENTITY_TYPE, SkyzerBeyond.id("domain/may_grief"));

    private DomainTags() {}
}
