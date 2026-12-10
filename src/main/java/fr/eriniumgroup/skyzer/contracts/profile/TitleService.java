package fr.eriniumgroup.skyzer.contracts.profile;

import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Titres : débloqués puis choisis. Seul un titre débloqué et encore défini s'affiche. */
public final class TitleService {

    private final ProfileData data;

    private TitleService(ProfileData data) {
        this.data = data;
    }

    public static TitleService get(MinecraftServer server) {
        return new TitleService(ProfileData.get(server));
    }

    /** Vrai si le titre vient d'être débloqué. */
    public boolean unlock(UUID player, String id) {
        boolean added = data.edit(player).titles.add(id);
        if (added) {
            data.setDirty();
        }
        return added;
    }

    public Set<String> unlocked(UUID player) {
        ProfileData.Profile p = data.players.get(player);
        return p == null ? Set.of() : Set.copyOf(p.titles);
    }

    /** {@code null} retire le titre. Faux si le titre n'est pas débloqué ou n'existe plus. */
    public boolean setActive(ServerPlayer player, @Nullable String id) {
        UUID uuid = player.getUUID();
        if (id != null && (!unlocked(uuid).contains(id) || !ContractsFiles.get().titles().containsKey(id))) {
            return false;
        }
        data.edit(uuid).title = id;
        data.setDirty();
        player.refreshDisplayName();
        player.refreshTabListName();
        return true;
    }

    public Optional<TitleDefinition> activeTitle(UUID player) {
        ProfileData.Profile p = data.players.get(player);
        return p == null || p.title == null ? Optional.empty()
                : Optional.ofNullable(ContractsFiles.get().titles().get(p.title));
    }
}
