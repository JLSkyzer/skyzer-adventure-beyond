package fr.eriniumgroup.skyzer.contracts.profile;

import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import net.minecraft.server.MinecraftServer;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Cosmétiques : particules et cadres d'avatar, débloqués puis choisis. */
public final class CosmeticService {

    private final ProfileData data;

    private CosmeticService(ProfileData data) {
        this.data = data;
    }

    public static CosmeticService get(MinecraftServer server) {
        return new CosmeticService(ProfileData.get(server));
    }

    public boolean unlock(UUID player, String id) {
        boolean added = data.edit(player).cosmetics.add(id);
        if (added) {
            data.setDirty();
        }
        return added;
    }

    public Set<String> unlocked(UUID player) {
        ProfileData.Profile p = data.players.get(player);
        return p == null ? Set.of() : Set.copyOf(p.cosmetics);
    }

    private boolean usable(UUID player, String id, CosmeticDefinition.Kind kind) {
        CosmeticDefinition def = ContractsFiles.get().cosmetics().get(id);
        return def != null && def.kind() == kind && unlocked(player).contains(id);
    }

    public boolean setActiveParticle(UUID player, @Nullable String id) {
        if (id != null && !usable(player, id, CosmeticDefinition.Kind.PARTICLE)) {
            return false;
        }
        data.edit(player).particle = id;
        data.setDirty();
        return true;
    }

    public boolean setActiveFrame(UUID player, @Nullable String id) {
        if (id != null && !usable(player, id, CosmeticDefinition.Kind.FRAME)) {
            return false;
        }
        data.edit(player).frame = id;
        data.setDirty();
        return true;
    }

    public Optional<CosmeticDefinition> activeParticle(UUID player) {
        ProfileData.Profile p = data.players.get(player);
        if (p == null || p.particle == null) {
            return Optional.empty();
        }
        // le staff peut avoir changé le genre de ce cosmétique depuis qu'il a été choisi
        return Optional.ofNullable(ContractsFiles.get().cosmetics().get(p.particle))
                .filter(d -> d.kind() == CosmeticDefinition.Kind.PARTICLE);
    }

    public Optional<String> activeFrameId(UUID player) {
        ProfileData.Profile p = data.players.get(player);
        return p == null ? Optional.empty() : Optional.ofNullable(p.frame);
    }

    /** La classe CSS du cadre actif, s'il existe encore. */
    public Optional<String> frameOf(UUID player) {
        return activeFrameId(player).map(id -> ContractsFiles.get().cosmetics().get(id))
                .filter(d -> d.kind() == CosmeticDefinition.Kind.FRAME).map(CosmeticDefinition::css);
    }
}
