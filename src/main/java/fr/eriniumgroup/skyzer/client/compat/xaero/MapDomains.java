package fr.eriniumgroup.skyzer.client.compat.xaero;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.highlight.ChunkHighlighter;

import java.util.List;

/** Domaines sur la carte de Xaero, avec leur nom au survol. */
public final class MapDomains extends ChunkHighlighter {

    public MapDomains() {
        super(true);
    }

    @Override
    protected int[] getColors(ResourceKey<Level> dim, int x, int z) {
        return DomainTint.colors(resultStore, dim, x, z);
    }

    @Override
    public int calculateRegionHash(ResourceKey<Level> dim, int regionX, int regionZ) {
        return DomainTint.hash(dim, regionX, regionZ);
    }

    @Override
    public boolean regionHasHighlights(ResourceKey<Level> dim, int regionX, int regionZ) {
        return DomainTint.any(dim, regionX, regionZ);
    }

    @Override
    public boolean chunkIsHighlit(ResourceKey<Level> dim, int x, int z) {
        return DomainTint.name(dim, x, z) != null;
    }

    @Override
    public Component getChunkHighlightSubtleTooltip(ResourceKey<Level> dim, int x, int z) {
        return DomainTint.name(dim, x, z);
    }

    @Override
    public Component getChunkHighlightBluntTooltip(ResourceKey<Level> dim, int x, int z) {
        return null;
    }

    @Override
    public void addMinimapBlockHighlightTooltips(List<Component> lines, ResourceKey<Level> dim, int blockX, int blockZ, int width) {
        // la minicarte a la sienne
    }
}
