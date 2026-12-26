package fr.eriniumgroup.skyzer.client.compat.xaero;

import fr.eriniumgroup.skyzer.client.domain.ClientDomains;
import fr.eriniumgroup.skyzer.domain.net.DomainArea;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** Couleurs des Domaines, au format des deux mods de Xaero. Lu par leurs fils de rendu : ne touche qu'à l'instantané. */
final class DomainTint {

    /** Une région de carte fait 32 × 32 chunks. */
    private static final int REGION = 5;
    private static final int FILL = 70, EDGE = 200;

    private DomainTint() {}

    /** Bleu, vert, rouge, opacité. */
    private static int pack(int rgb, int opacity) {
        return (rgb & 0xFF) << 24 | (rgb >> 8 & 0xFF) << 16 | (rgb >> 16 & 0xFF) << 8 | opacity;
    }

    /** Remplit {@code out} : milieu, nord, est, sud, ouest. {@code null} : pas de Domaine ici. */
    @Nullable
    static int[] colors(int[] out, ResourceKey<Level> dim, int x, int z) {
        DomainArea a = ClientDomains.at(dim, x, z);
        if (a == null) {
            return null;
        }
        int fill = pack(a.color(), FILL), edge = pack(a.color(), EDGE);
        out[0] = fill;
        out[1] = ClientDomains.at(dim, x, z - 1) == a ? fill : edge;
        out[2] = ClientDomains.at(dim, x + 1, z) == a ? fill : edge;
        out[3] = ClientDomains.at(dim, x, z + 1) == a ? fill : edge;
        out[4] = ClientDomains.at(dim, x - 1, z) == a ? fill : edge;
        return out;
    }

    /** Change dès qu'un Domaine de cette région change de forme ou de couleur ; 0 : il n'y en a pas. */
    static int hash(ResourceKey<Level> dim, int regionX, int regionZ) {
        int h = 0;
        for (DomainArea a : ClientDomains.in(dim)) {
            for (long c : a.chunks()) {
                if (ChunkPos.getX(c) >> REGION == regionX && ChunkPos.getZ(c) >> REGION == regionZ) {
                    h = h * 31 + Long.hashCode(c) * 17 + a.color() + 1;
                }
            }
        }
        return h;
    }

    static boolean any(ResourceKey<Level> dim, int regionX, int regionZ) {
        for (DomainArea a : ClientDomains.in(dim)) {
            for (long c : a.chunks()) {
                if (ChunkPos.getX(c) >> REGION == regionX && ChunkPos.getZ(c) >> REGION == regionZ) {
                    return true;
                }
            }
        }
        return false;
    }

    @Nullable
    static Component name(ResourceKey<Level> dim, int x, int z) {
        DomainArea a = ClientDomains.at(dim, x, z);
        return a == null ? null : a.title().copy().withStyle(s -> s.withColor(a.color()));
    }
}
