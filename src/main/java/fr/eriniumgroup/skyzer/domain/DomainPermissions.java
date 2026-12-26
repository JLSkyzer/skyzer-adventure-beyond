package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;
import fr.eriniumgroup.api.RankAPI;
import fr.eriniumgroup.skyzer.crew.CrewMember;
import fr.eriniumgroup.skyzer.crew.CrewService;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/** Permissions des Domaines déclarées à Erinium Rank. 0 : la limite de la configuration. */
public final class DomainPermissions {

    public static final String BYPASS = "skyzer_beyond.domain.bypass";
    public static final PermissionKey<Integer> MAX_CHUNKS = PermissionKeys.register(PermissionKey.integer(
            "skyzer_beyond.domain.max_chunks", 0, "Chunks de Domaine au plus (0 : configuration)"));
    public static final PermissionKey<Integer> MAX_DOMAINS = PermissionKeys.register(PermissionKey.integer(
            "skyzer_beyond.domain.max_domains", 0, "Domaines au plus (0 : configuration)"));
    public static final PermissionKey<Integer> MAX_LOADED = PermissionKeys.register(PermissionKey.integer(
            "skyzer_beyond.domain.max_loaded", 0, "Chunks gardés chargés au plus (0 : amélioration Ancrage seule)"));

    private DomainPermissions() {}

    /** Charge la classe : les clés s'enregistrent. */
    public static void init() {}

    /** La meilleure valeur du propriétaire, ou des membres de l'Équipage, connectés ou non. */
    static int best(MinecraftServer server, DomainOwner owner, PermissionKey<Integer> key) {
        if (!owner.crew()) {
            return of(owner.id(), key);
        }
        return CrewService.get(server).byId(owner.id()).map(c -> c.members().stream().map(CrewMember::id)
                .mapToInt(id -> of(id, key)).max().orElse(0)).orElse(0);
    }

    private static int of(UUID player, PermissionKey<Integer> key) {
        Integer v = RankAPI.get(player, key);
        return v == null ? 0 : v;
    }
}
