package fr.eriniumgroup.skyzer.client.compat.xaero;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.common.minimap.highlight.ChunkHighlighter;
import xaero.hud.minimap.info.render.compile.InfoDisplayCompiler;

/** Domaines sur la minicarte de Xaero ; le nom du lieu s'écrit dessous. */
public final class MinimapDomains extends ChunkHighlighter {

    public MinimapDomains() {
        super(true);
    }

    @Override
    protected int[] getColors(ResourceKey<Level> dim, int x, int z) {
        return DomainTint.colors(resultStore, dim, x, z);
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
    public void addChunkHighlightTooltips(InfoDisplayCompiler lines, ResourceKey<Level> dim, int x, int z, int width) {
        Component name = DomainTint.name(dim, x, z);
        if (name != null) {
            lines.addLine(name);
        }
    }
}
