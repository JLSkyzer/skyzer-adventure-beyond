package fr.eriniumgroup.skyzer.actionlog.lookup;

import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Function;

/** Une ligne d'historique ; pseudos et commandes sont des données, jamais interprétés. */
public final class ResultFormatter {

    private ResultFormatter() {}

    public static MutableComponent line(ActionRecord r, long now) {
        return line(r, now, ResultFormatter::subject);
    }

    /** {@code subject} nomme la cible (objet, bloc, tueur, commande). */
    static MutableComponent line(ActionRecord r, long now, Function<ActionRecord, Component> subject) {
        Component ago = Formats.duration(now - r.time());
        String key = "actionlog.line." + r.type().alias();
        return switch (r.type()) {
            case ITEM_TAKE, ITEM_PUT, ITEM_DROP, ITEM_PICKUP -> Texts.tr(key, ago, r.actor(), r.count(), subject.apply(r), r.x(), r.y(), r.z());
            case EXPLOSION, PLAYER_DEATH -> Texts.tr(key, ago, r.actor(), subject.apply(r), r.extra(), r.x(), r.y(), r.z());
            case LOGIN, LOGOUT -> Texts.tr(key, ago, r.actor(), r.x(), r.y(), r.z());
            default -> Texts.tr(key, ago, r.actor(), subject.apply(r), r.x(), r.y(), r.z());
        };
    }

    /** Nom traduit de la cible quand son identifiant existe, sinon le texte brut. */
    private static Component subject(ActionRecord r) {
        String target = r.target();
        switch (r.type()) {
            case ITEM_TAKE, ITEM_PUT, ITEM_DROP, ITEM_PICKUP -> {
                ResourceLocation id = ResourceLocation.tryParse(target);
                if (id != null && ForgeRegistries.ITEMS.containsKey(id)) {
                    return Component.translatable(ForgeRegistries.ITEMS.getValue(id).getDescriptionId());
                }
            }
            case BLOCK_PLACE, BLOCK_BREAK, EXPLOSION, CONTAINER_OPEN -> {
                ResourceLocation id = ResourceLocation.tryParse(target);
                if (id != null && ForgeRegistries.BLOCKS.containsKey(id)) {
                    return Component.translatable(ForgeRegistries.BLOCKS.getValue(id).getDescriptionId());
                }
            }
            case PLAYER_DEATH -> {
                ResourceLocation id = target.startsWith("#") ? ResourceLocation.tryParse(target.substring(1)) : null;
                if (id != null && ForgeRegistries.ENTITY_TYPES.containsKey(id)) {
                    return Component.translatable(ForgeRegistries.ENTITY_TYPES.getValue(id).getDescriptionId());
                }
            }
            case STAFF_COMMAND, LOGIN, LOGOUT -> { }
        }
        return Component.literal(target);
    }
}
