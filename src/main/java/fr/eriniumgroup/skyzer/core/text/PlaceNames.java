package fr.eriniumgroup.skyzer.core.text;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** Nom d'une dimension ou d'une structure : ni le jeu ni les mods n'en donnent. Inconnue de nous, son identifiant mis au propre. */
public final class PlaceNames {

    private PlaceNames() {}

    public static MutableComponent dimension(ResourceLocation id) {
        return named("dimension", id);
    }

    public static MutableComponent structure(ResourceLocation id) {
        return named("structure", id);
    }

    private static MutableComponent named(String kind, ResourceLocation id) {
        return Component.translatableWithFallback("skyzer_beyond." + kind + "." + id.getNamespace() + "." + id.getPath(), pretty(id));
    }

    /** « minecraft:ancient_city » se lit « Ancient city ». */
    public static String pretty(ResourceLocation id) {
        String s = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace('_', ' ').trim();
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
