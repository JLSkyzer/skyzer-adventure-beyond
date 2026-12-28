package fr.eriniumgroup.skyzer.warehouse.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.crew.web.CrewScreen;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.warehouse.Guest;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Onglet « Accès » du Panneau (S11) : la liste blanche d'un propriétaire seul, ou les droits des rangs de son Équipage. */
final class AccessFeed {

    /** Joueurs connectés proposés à l'ajout. */
    private static final int NEAR = 24;

    private AccessFeed() {}

    static JsonObject json(MinecraftServer server, WarehouseBlockEntity at) {
        JsonObject o = new JsonObject();
        DomainOwner owner = WarehouseAccess.owner(at);
        if (owner == null) {
            o.addProperty("mode", "open");
            return o;
        }
        UUID crew = owner.crew() ? owner.id() : CrewIndex.crewOf(owner.id());
        if (crew != null) {
            CrewService.get(server).byId(crew).ifPresent(c -> crew(o, c));
            return o;
        }
        o.addProperty("mode", "list");
        o.add("owner", AvatarJson.of(server, owner.id()));
        JsonArray guests = new JsonArray(), near = new JsonArray();
        WarehouseService service = WarehouseService.get(server);
        for (Guest g : service.guests(owner.id())) {
            JsonObject x = new JsonObject();
            x.addProperty("id", g.id().toString());
            x.addProperty("name", g.name());
            x.add("avatar", AvatarJson.of(server, g.id()));
            JsonObject rights = new JsonObject();
            for (WarehouseRight r : WarehouseRight.values()) {
                rights.addProperty(r.id(), g.has(r));
            }
            x.add("rights", rights);
            guests.add(x);
        }
        server.getPlayerList().getPlayers().stream().filter(p -> !p.getUUID().equals(owner.id()) && service.guest(owner.id(), p.getUUID()) == null).limit(NEAR).forEach(p -> {
            JsonObject x = new JsonObject();
            x.addProperty("name", p.getGameProfile().getName());
            x.add("avatar", AvatarJson.of(server, p.getUUID()));
            near.add(x);
        });
        o.add("guests", guests);
        o.add("near", near);
        return o;
    }

    private static void crew(JsonObject o, Crew c) {
        o.addProperty("mode", "crew");
        o.addProperty("name", c.name());
        o.addProperty("tag", c.tag());
        o.add("crest", CrewScreen.json(c.crest()));
        JsonArray ranks = new JsonArray();
        for (CrewRank r : CrewRank.values()) {
            JsonObject x = new JsonObject();
            x.addProperty("id", r.id());
            x.addProperty("name", c.rankName(r) == null ? "" : c.rankName(r));
            JsonObject rights = new JsonObject();
            for (WarehouseRight w : WarehouseRight.values()) {
                rights.addProperty(w.id(), c.has(r, w.rank()));
            }
            x.add("rights", rights);
            ranks.add(x);
        }
        o.add("ranks", ranks);
    }

    /** Ce que ce joueur peut faire : la page ne montre que cela. */
    static JsonArray mine(java.util.function.Predicate<WarehouseRight> may) {
        JsonArray a = new JsonArray();
        for (WarehouseRight r : WarehouseRight.values()) {
            if (may.test(r)) {
                a.add(r.id());
            }
        }
        return a;
    }

    /** Propriétaire dont on tient la liste blanche ici ; {@code null} : un Équipage décide, ou personne. */
    @Nullable
    private static UUID keeper(WarehouseBlockEntity at) {
        DomainOwner o = WarehouseAccess.owner(at);
        return o == null || o.crew() || CrewIndex.crewOf(o.id()) != null ? null : o.id();
    }

    static void invite(ServerPlayer p, WarehouseBlockEntity at, String name) {
        UUID owner = keeper(at);
        GameProfile who = owner == null || name.isBlank() ? null : PlayerLookup.resolve(p.server, name.strip()).orElse(null);
        if (who == null) {
            CraftHandlers.say(p, PanelHandlers.SCREEN, Texts.tr("warehouse.access.unknown"), false);
        } else if (!who.getId().equals(owner) && WarehouseService.get(p.server).guest(owner, who.getId()) == null
                && !WarehouseService.get(p.server).welcome(owner, new Guest(who.getId(), who.getName(), Guest.START))) {
            CraftHandlers.say(p, PanelHandlers.SCREEN, Texts.tr("warehouse.access.many"), false);
        }
    }

    static void expel(ServerPlayer p, WarehouseBlockEntity at, @Nullable UUID who) {
        UUID owner = keeper(at);
        if (owner != null && who != null) {
            WarehouseService.get(p.server).expel(owner, who);
        }
    }

    static void right(ServerPlayer p, WarehouseBlockEntity at, @Nullable UUID who, @Nullable WarehouseRight right, boolean on) {
        UUID owner = keeper(at);
        Guest g = owner == null || who == null || right == null ? null : WarehouseService.get(p.server).guest(owner, who);
        if (g != null) {
            WarehouseService.get(p.server).welcome(owner, g.with(right, on));
        }
    }
}
