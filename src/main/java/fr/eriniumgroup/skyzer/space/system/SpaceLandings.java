package fr.eriniumgroup.skyzer.space.system;

import earth.terrarium.adastra.api.planets.PlanetApi;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Où chaque joueur est déjà arrivé par ses propres moyens (fusée, ou chute depuis une orbite). Une commande de
 * téléportation ne mène à une planète que ceux qui s'y sont posés une fois.
 */
public final class SpaceLandings extends SavedData {

    private final Map<UUID, Set<ResourceKey<Level>>> byPlayer = new HashMap<>();

    public static SpaceLandings get(MinecraftServer server) {
        return SkyzerData.get(server, "skyzer_beyond_landings", SpaceLandings::load, SpaceLandings::new);
    }

    /** Planète, lune ou orbite : on n'y va pas à pied. */
    public static boolean needsRocket(ResourceKey<Level> dim) {
        return dim != Level.OVERWORLD && (PlanetApi.API.isExtraterrestrial(dim) || PlanetApi.API.isSpace(dim));
    }

    public boolean mayJump(UUID player, ResourceKey<Level> dim) {
        return !needsRocket(dim) || byPlayer.getOrDefault(player, Set.of()).contains(dim);
    }

    public void landed(UUID player, ResourceKey<Level> dim) {
        if (needsRocket(dim) && byPlayer.computeIfAbsent(player, k -> new HashSet<>()).add(dim)) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag players = new CompoundTag();
        byPlayer.forEach((id, dims) -> {
            ListTag list = new ListTag();
            dims.forEach(d -> list.add(StringTag.valueOf(d.location().toString())));
            players.put(id.toString(), list);
        });
        tag.put("Players", players);
        return tag;
    }

    private static SpaceLandings load(CompoundTag tag) {
        SpaceLandings out = new SpaceLandings();
        CompoundTag players = tag.getCompound("Players");
        for (String id : players.getAllKeys()) {
            Set<ResourceKey<Level>> dims = new HashSet<>();
            for (Tag t : players.getList(id, Tag.TAG_STRING)) {
                ResourceLocation dim = ResourceLocation.tryParse(t.getAsString());
                if (dim != null) {
                    dims.add(ResourceKey.create(Registries.DIMENSION, dim));
                }
            }
            out.byPlayer.put(UUID.fromString(id), dims);
        }
        return out;
    }
}
