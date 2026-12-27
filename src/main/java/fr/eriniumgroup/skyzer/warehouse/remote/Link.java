package fr.eriniumgroup.skyzer.warehouse.remote;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Une puce, vue du serveur : l'Entrepôt qu'elle désigne, son nom et sa couleur. L'objet ne porte que l'identifiant.
 *
 * @param store Terminal d'enregistrement
 * @param owner propriétaire de ce Terminal : ses droits se relisent même quand il dort
 */
public record Link(UUID id, UUID store, GlobalPos at, @Nullable UUID owner, String name, int color) {

    /** Couleurs au choix. */
    public static final int[] COLORS = {0xFF7A45, 0xFBBF24, 0x34D399, 0x38BDF8, 0x6366F1, 0xA855F7, 0xF472B6, 0xE5E7EB};

    public Link named(String n, int c) {
        return new Link(id, store, at, owner, n, Math.floorMod(c, COLORS.length));
    }

    public Link movedTo(UUID other, GlobalPos where, @Nullable UUID whose) {
        return new Link(id, other, where, whose, name, color);
    }

    public int rgb() {
        return COLORS[Math.floorMod(color, COLORS.length)];
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putUUID("Store", store);
        t.putString("Dim", at.dimension().location().toString());
        t.putLong("Pos", at.pos().asLong());
        if (owner != null) {
            t.putUUID("Owner", owner);
        }
        t.putString("Name", name);
        t.putInt("Color", color);
        return t;
    }

    @Nullable
    public static Link load(CompoundTag t) {
        ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
        return dim == null || !t.hasUUID("Id") || !t.hasUUID("Store") ? null : new Link(t.getUUID("Id"), t.getUUID("Store"),
                GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLong("Pos"))),
                t.hasUUID("Owner") ? t.getUUID("Owner") : null, t.getString("Name"), t.getInt("Color"));
    }
}
