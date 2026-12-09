package fr.eriniumgroup.skyzer.messenger;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Un terminal connu du service : identifiant stable (suit l'objet démonté puis reposé), position, propriétaire, famille. */
public record TerminalRef(UUID id, GlobalPos pos, @Nullable UUID owner, TerminalKind kind) {

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Dim", pos.dimension().location().toString());
        t.putLong("Pos", pos.pos().asLong());
        if (owner != null) {
            t.putUUID("Owner", owner);
        }
        t.putString("Kind", kind.name());
        return t;
    }

    @Nullable
    public static TerminalRef fromTag(CompoundTag t) {
        ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
        if (dim == null || !t.hasUUID("Id")) {
            return null;
        }
        TerminalKind kind;
        try {
            kind = TerminalKind.valueOf(t.getString("Kind"));
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new TerminalRef(t.getUUID("Id"),
                GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLong("Pos"))),
                t.hasUUID("Owner") ? t.getUUID("Owner") : null, kind);
    }
}
