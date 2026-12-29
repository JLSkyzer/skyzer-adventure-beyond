package fr.eriniumgroup.skyzer.exchange.trade;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.essentials.chat.IgnoreService;
import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Échanges à distance (§9.1). Tout se passe sur le fil serveur : demande, garde des objets, double validation,
 * conclusion en un seul appel. Toute fin d'un échange passe par {@link #close}, une seule fois par séance.
 */
public final class TradeService {

    public enum RequestResult { SENT, TOO_FAR, OTHER_DIMENSION, BUSY, SELF, FAKE, UNAVAILABLE }

    public enum CancelReason { CLOSED, DISCONNECT, DEATH, MANUAL, INVALID }

    /** Marques des séances terminées, écrites avec le fichier du joueur : voir {@link TradeRecovery.Mark}. */
    private static final String MARKS = "skyzer_trade_marks";
    private static final int MARKS_MAX = 16;

    private static TradeService instance;

    private final MinecraftServer server;
    private final TradeRequests requests = new TradeRequests();
    private final Map<UUID, TradeSession> byPlayer = new LinkedHashMap<>();

    private TradeService(MinecraftServer server) {
        this.server = server;
    }

    public static TradeService get(MinecraftServer server) {
        if (instance == null || instance.server != server) {
            instance = new TradeService(server);
        }
        return instance;
    }

    public Optional<TradeSession> sessionOf(UUID player) {
        return Optional.ofNullable(byPlayer.get(player));
    }

    private static boolean usable(ServerPlayer p) {
        return Guard.realPlayer(p) && p.isAlive() && !p.isSpectator();
    }

    /** Portée et dimension (§9.1 : partout par défaut). */
    public static RequestResult reach(ServerPlayer from, ServerPlayer to) {
        boolean sameDimension = from.level().dimension() == to.level().dimension();
        if (!sameDimension && !ExchangeConfig.tradeCrossDimension()) {
            return RequestResult.OTHER_DIMENSION;
        }
        int max = ExchangeConfig.tradeMaxDistance();
        if (max >= 0) {
            if (!sameDimension) {
                return RequestResult.OTHER_DIMENSION;
            }
            if (from.distanceToSqr(to) > (double) max * max) {
                return RequestResult.TOO_FAR;
            }
        }
        return RequestResult.SENT;
    }

    private RequestResult check(ServerPlayer from, ServerPlayer to) {
        if (!Guard.realPlayer(from) || !Guard.realPlayer(to)) {
            return RequestResult.FAKE;
        }
        if (from.getUUID().equals(to.getUUID())) {
            return RequestResult.SELF;
        }
        if (!ExchangeConfig.enabled() || !usable(from) || !usable(to)) {
            return RequestResult.UNAVAILABLE;
        }
        if (byPlayer.containsKey(from.getUUID()) || byPlayer.containsKey(to.getUUID())) {
            return RequestResult.BUSY;
        }
        return reach(from, to);
    }

    /** Envoie une demande. Un destinataire qui ignore l'émetteur ne reçoit rien, sans que celui-ci le sache. */
    public RequestResult request(ServerPlayer from, ServerPlayer to) {
        RequestResult r = check(from, to);
        if (r != RequestResult.SENT || IgnoreService.get(server).isIgnoring(to.getUUID(), from.getUUID())) {
            return r;
        }
        long now = server.getTickCount();
        if (requests.put(to.getUUID(), from.getUUID(), now, now + ExchangeConfig.tradeRequestSeconds() * 20L)) {
            String name = from.getGameProfile().getName();
            to.sendSystemMessage(Texts.tr("exchange.trade.request", name)
                    .append(" ").append(button("exchange.trade.accept", "/trade accept " + name, 0x55FF55))
                    .append(" ").append(button("exchange.trade.deny", "/trade deny " + name, 0xFF5555)));
            TradePicker.refresh(to);
        }
        return r;
    }

    /** Joueurs qui ont demandé un échange à celui-ci et attendent sa réponse. */
    public java.util.List<UUID> waiting(UUID player) {
        return requests.waiting(player, server.getTickCount());
    }

    private static Component button(String key, String command, int color) {
        return Texts.tr(key).withStyle(Style.EMPTY.withColor(color)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    public boolean deny(ServerPlayer to, ServerPlayer from) {
        boolean had = requests.take(to.getUUID(), from.getUUID(), server.getTickCount());
        if (had) {
            from.sendSystemMessage(Texts.tr("exchange.trade.denied", to.getGameProfile().getName()));
        }
        return had;
    }

    public boolean accept(ServerPlayer to, ServerPlayer from) {
        if (!requests.take(to.getUUID(), from.getUUID(), server.getTickCount()) || check(from, to) != RequestResult.SENT) {
            return false;
        }
        TradeSession s = new TradeSession(from.getUUID(), to.getUUID(), ExchangeConfig.tradeRelockTicks());
        TradeEscrowData data = TradeEscrowData.get(server);
        data.items(s.id(), s.playerA());
        data.items(s.id(), s.playerB());
        data.setDirty();
        open(from, to, s);
        open(to, from, s);
        // La séance n'est active qu'une fois les deux menus ouverts : l'ouverture ferme un autre menu éventuel.
        byPlayer.put(s.playerA(), s);
        byPlayer.put(s.playerB(), s);
        return true;
    }

    private void open(ServerPlayer p, ServerPlayer other, TradeSession s) {
        TradeEscrowData data = TradeEscrowData.get(server);
        EscrowContainer mine = new EscrowContainer(data, s.id(), p.getUUID(), () -> sync(s));
        EscrowContainer theirs = new EscrowContainer(data, s.id(), other.getUUID(), () -> {});
        JsonObject init = state(p, s);
        s.sent[s.index(p.getUUID())] = init.deepCopy();
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new TradeMenu(id, inv, mine, theirs, s),
                Component.literal(other.getGameProfile().getName())), buf -> {}, TradeMenu.SCREEN, init, null);
    }

    // ---------------------------------------------------------------- état de la page

    JsonObject state(ServerPlayer p, TradeSession s) {
        UUID otherId = s.other(p.getUUID());
        ServerPlayer other = server.getPlayerList().getPlayer(otherId);
        JsonObject o = new JsonObject();
        o.addProperty("rev", s.revision);
        o.addProperty("lockMillis", s.revision > 1 ? ExchangeConfig.tradeRelockTicks() * 50 : 0);
        o.add("me", side(p, s, p.getUUID()));
        o.add("partner", side(p, s, otherId));
        o.add("partnerName", WebJson.text(Component.literal(other == null ? "?" : other.getGameProfile().getName())));
        String message = s.message[s.index(p.getUUID())];
        if (message != null) {
            JsonObject m = new JsonObject();
            m.addProperty("key", "skyzer_beyond.exchange.trade.msg." + message);
            o.add("message", m);
        }
        return o;
    }

    private JsonObject side(ServerPlayer viewer, TradeSession s, UUID who) {
        JsonObject o = new JsonObject();
        o.addProperty("money", s.money(who));
        o.addProperty("moneyText", Money.format(s.money(who), Money.locale(viewer)));
        o.addProperty("status", s.status(who).name().toLowerCase(Locale.ROOT));
        o.add("avatar", AvatarJson.of(server, who));
        return o;
    }

    /** Envoie à chacun ce qui a changé depuis son dernier état. */
    private void flush(TradeSession s) {
        if (s.closed) {
            return;
        }
        for (UUID id : List.of(s.playerA(), s.playerB())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                continue;
            }
            int i = s.index(id);
            JsonObject now = state(p, s);
            JsonObject patch = TradeSession.diff(s.sent[i] == null ? new JsonObject() : s.sent[i], now);
            if (patch.size() == 0) {
                continue;
            }
            s.sent[i] = now;
            s.lastPatch[i] = patch;
            s.patchCount++;
            WebNet.patch(p, TradeMenu.SCREEN, patch);
        }
    }

    /** Toute modification d'offre : validations annulées, verrou, nouveau numéro d'offre. */
    private void offerChanged(TradeSession s) {
        s.revision++;
        s.message[0] = null;
        s.message[1] = null;
        s.state.onOfferChanged(server.getTickCount());
        flush(s);
    }

    /** Compare la garde à ce qui a été vu : couvre aussi une pile modifiée sans prévenir le conteneur. */
    void sync(TradeSession s) {
        if (s.closed) {
            return;
        }
        TradeEscrowData data = TradeEscrowData.get(server);
        boolean changed = false;
        for (UUID id : List.of(s.playerA(), s.playerB())) {
            var live = data.items(s.id(), id);
            List<ItemStack> seen = s.seen.get(s.index(id));
            for (int i = 0; i < live.size(); i++) {
                if (!ItemStack.matches(live.get(i), seen.get(i))) {
                    seen.set(i, live.get(i).copy());
                    changed = true;
                }
            }
        }
        if (changed) {
            data.setDirty();
            offerChanged(s);
        }
    }

    private void note(TradeSession s, UUID player, String message) {
        s.message[s.index(player)] = message;
        flush(s);
    }

    // ---------------------------------------------------------------- actions

    public boolean setMoney(ServerPlayer p, String text) {
        TradeSession s = byPlayer.get(p.getUUID());
        if (s == null || !usable(p)) {
            return false;
        }
        var cents = Money.parse(text == null || text.isBlank() ? "0" : text);
        if (cents.isEmpty()) {
            note(s, p.getUUID(), "invalid_amount");
            return false;
        }
        long v = cents.getAsLong();
        if (v > EconomyService.get(server).balance(p.getUUID())) {
            note(s, p.getUUID(), "insufficient");
            return false;
        }
        int i = s.index(p.getUUID());
        if (s.money[i] != v) {
            s.money[i] = v;
            offerChanged(s);
        }
        return true;
    }

    /** @param revision numéro de l'offre que le joueur avait sous les yeux. */
    public boolean validate(ServerPlayer p, int revision) {
        TradeSession s = byPlayer.get(p.getUUID());
        if (s == null || !usable(p)) {
            return false;
        }
        sync(s);
        if (revision != s.revision) {
            note(s, p.getUUID(), "changed");
            return false;
        }
        long now = server.getTickCount();
        if (!s.state.validate(s.side(p.getUUID()), now)) {
            note(s, p.getUUID(), s.state.lockRemaining(now) > 0 ? "locked" : "wait_partner");
            return false;
        }
        s.message[0] = null;
        s.message[1] = null;
        flush(s);
        if (s.state.bothConfirmed()) {
            execute(s);
        }
        return true;
    }

    private static boolean menuOpen(ServerPlayer p, TradeSession s) {
        return p.containerMenu instanceof TradeMenu m && m.session() == s;
    }

    /** Contrôles d'abord, puis toutes les mutations dans le même appel. */
    private void execute(TradeSession s) {
        sync(s);
        if (s.closed || !s.state.bothConfirmed()) {
            return;
        }
        ServerPlayer a = server.getPlayerList().getPlayer(s.playerA());
        ServerPlayer b = server.getPlayerList().getPlayer(s.playerB());
        if (a == null || b == null || !usable(a) || !usable(b) || !menuOpen(a, s) || !menuOpen(b, s)) {
            cancel(s.id(), CancelReason.INVALID);
            return;
        }
        EconomyService eco = EconomyService.get(server);
        long fromA = s.money[0], fromB = s.money[1];
        long balA = eco.balance(a.getUUID()), balB = eco.balance(b.getUUID());
        if (balA < fromA || balB < fromB) {
            offerChanged(s);
            note(s, balA < fromA ? a.getUUID() : b.getUUID(), "insufficient");
            return;
        }
        // Plafond des comptes, y compris entre les deux virements : après ce contrôle ils ne peuvent plus échouer.
        if (balB > Money.MAX_CENTS - fromA || balA - fromA > Money.MAX_CENTS - fromB) {
            offerChanged(s);
            return;
        }
        String ref = "trade:" + s.id();
        if (fromA > 0) {
            eco.transfer(a.getUUID(), b.getUUID(), fromA, TxType.TRADE, ref);
        }
        if (fromB > 0) {
            eco.transfer(b.getUUID(), a.getUUID(), fromB, TxType.TRADE, ref);
        }
        eco.handled(a, fromB - fromA);
        eco.handled(b, fromA - fromB);
        List<ItemStack> carriedA = takeCarried(a, s);
        List<ItemStack> carriedB = takeCarried(b, s);
        Map<UUID, List<ItemStack>> escrow = close(s);
        a.closeContainer();
        b.closeContainer();
        List<ItemStack> toA = join(escrow.get(b.getUUID()), carriedA);
        List<ItemStack> toB = join(escrow.get(a.getUUID()), carriedB);
        mark(a, s.id(), true, deliver(a, toA, s, "exchange.trade.mail_received"), toB, fromA - fromB);
        mark(b, s.id(), true, deliver(b, toB, s, "exchange.trade.mail_received"), toA, fromB - fromA);
        a.sendSystemMessage(Texts.tr("exchange.trade.done", b.getGameProfile().getName()));
        b.sendSystemMessage(Texts.tr("exchange.trade.done", a.getGameProfile().getName()));
        QuestEvents.fire(a, QuestEvent.TRADE_DONE);
        QuestEvents.fire(b, QuestEvent.TRADE_DONE);
    }

    private static List<ItemStack> join(List<ItemStack> a, List<ItemStack> b) {
        List<ItemStack> out = new ArrayList<>(b);
        if (a != null) {
            out.addAll(a);
        }
        return out;
    }

    /** Remet à un joueur. @return ce qui n'est pas entré dans son inventaire et se trouve au courrier. */
    private List<ItemStack> deliver(ServerPlayer p, List<ItemStack> items, TradeSession s, String subject) {
        String ref = "trade:" + s.id();
        if (ExchangeDelivery.giveAll(p, items, MailKind.DELIVERY, Texts.tr(subject), ref) == 0) {
            return List.of();
        }
        return MailService.get(server).inbox(p.getUUID()).stream().filter(m -> m.body().equals(ref))
                .flatMap(m -> m.items().stream()).toList();
    }

    /** L'objet tenu à la souris fait partie des affaires du joueur : il ne doit ni tomber ni se perdre. */
    private static List<ItemStack> takeCarried(ServerPlayer p, TradeSession s) {
        List<ItemStack> out = new ArrayList<>();
        if (menuOpen(p, s) && !p.containerMenu.getCarried().isEmpty()) {
            out.add(p.containerMenu.getCarried().copy());
            p.containerMenu.setCarried(ItemStack.EMPTY);
        }
        return out;
    }

    /** Marque la séance terminée et vide sa garde : tout appel suivant sur elle ne fait rien. */
    private Map<UUID, List<ItemStack>> close(TradeSession s) {
        s.closed = true;
        byPlayer.remove(s.playerA(), s);
        byPlayer.remove(s.playerB(), s);
        return TradeEscrowData.get(server).remove(s.id());
    }

    public void cancel(UUID sessionId, CancelReason reason) {
        byPlayer.values().stream().filter(s -> s.id().equals(sessionId)).findFirst()
                .ifPresent(s -> end(s, reason, null));
    }

    /** Annulation par un joueur donné (déconnexion, mort, fermeture, bouton). */
    public void cancelFor(ServerPlayer p, CancelReason reason) {
        TradeSession s = byPlayer.get(p.getUUID());
        if (s != null) {
            end(s, reason, p);
        }
    }

    /**
     * Rend à chacun ses objets (§9.1 « déconnexion, mort ou fermeture = tout revient »). Les affaires d'un mort, ou
     * d'un joueur absent, partent au Relais postal ; celles d'un joueur qui se déconnecte reviennent dans son
     * inventaire, qui est écrit après l'évènement.
     */
    private void end(TradeSession s, CancelReason reason, ServerPlayer cause) {
        if (s.closed) {
            return;
        }
        SkyzerBeyond.LOGGER.debug("[Trade] session {} closed: {}", s.id(), reason);
        Map<UUID, ServerPlayer> players = new LinkedHashMap<>();
        Map<UUID, List<ItemStack>> carried = new LinkedHashMap<>();
        for (UUID id : List.of(s.playerA(), s.playerB())) {
            ServerPlayer p = cause != null && id.equals(cause.getUUID()) ? cause : server.getPlayerList().getPlayer(id);
            players.put(id, p);
            carried.put(id, p == null ? List.of() : takeCarried(p, s));
        }
        // Les menus à refermer sont relevés avant que la séance soit close.
        List<ServerPlayer> toClose = new ArrayList<>();
        players.forEach((id, p) -> {
            boolean closingItself = p != null && p == cause
                    && (reason == CancelReason.CLOSED || reason == CancelReason.DISCONNECT || reason == CancelReason.DEATH);
            if (p != null && !closingItself && menuOpen(p, s)) {
                toClose.add(p);
            }
        });
        Map<UUID, List<ItemStack>> escrow = close(s);
        toClose.forEach(ServerPlayer::closeContainer);
        players.forEach((id, p) -> {
            List<ItemStack> items = join(escrow.get(id), carried.get(id));
            boolean dead = p != null && (!p.isAlive() || reason == CancelReason.DEATH && p == cause);
            if (p == null || dead) {
                if (!items.isEmpty()) {
                    ExchangeDelivery.toMail(server, id, items, MailKind.SYSTEM,
                            Texts.tr("exchange.trade.mail_cancelled"), "", 0);
                }
                return;
            }
            mark(p, s.id(), false, deliver(p, items, s, "exchange.trade.mail_cancelled"), List.of(), 0);
            if (reason != CancelReason.DISCONNECT || p != cause) {
                p.sendSystemMessage(Texts.tr("exchange.trade.cancelled"));
            }
        });
    }

    public void cancelAll(CancelReason reason) {
        new ArrayList<>(byPlayer.values()).forEach(s -> end(s, reason, null));
    }

    void forget(UUID player) {
        requests.forget(player);
    }

    /** Chaque tick : modifications passées sans prévenir. */
    void tick() {
        if (!byPlayer.isEmpty()) {
            new ArrayList<>(byPlayer.values()).forEach(this::sync);
        }
    }

    // ---------------------------------------------------------------- reprise après arrêt brutal

    private static void mark(Player p, UUID session, boolean concluded, List<ItemStack> overflow,
                             List<ItemStack> partner, long partnerCents) {
        CompoundTag root = p.getPersistentData();
        CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        ListTag list = kept.getList(MARKS, Tag.TAG_COMPOUND);
        CompoundTag mark = new CompoundTag();
        mark.putUUID("Id", session);
        mark.putBoolean("Concluded", concluded);
        mark.put("Overflow", save(overflow));
        mark.put("Partner", save(partner));
        mark.putLong("PartnerCents", partnerCents);
        list.add(mark);
        while (list.size() > MARKS_MAX) {
            list.remove(0);
        }
        kept.put(MARKS, list);
        root.put(Player.PERSISTED_NBT_TAG, kept);
    }

    private static ListTag save(List<ItemStack> stacks) {
        ListTag list = new ListTag();
        ExchangeDelivery.split(stacks).forEach(i -> list.add(i.save(new CompoundTag())));
        return list;
    }

    private static List<ItemStack> load(ListTag list) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = ItemStack.of(list.getCompound(i));
            if (!stack.isEmpty()) {
                out.add(stack);
            }
        }
        return out;
    }

    /** La marque de cette séance dans le fichier du joueur tel qu'écrit sur le disque, ou {@code null}. */
    private TradeRecovery.Mark<ItemStack> markOnDisk(UUID owner, UUID session) {
        File f = new File(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).toFile(), owner + ".dat");
        if (!f.isFile()) {
            return null;
        }
        try {
            ListTag list = NbtIo.readCompressed(f).getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG)
                    .getList(MARKS, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag mark = list.getCompound(i);
                if (mark.getUUID("Id").equals(session)) {
                    return new TradeRecovery.Mark<>(mark.getBoolean("Concluded"),
                            load(mark.getList("Overflow", Tag.TAG_COMPOUND)),
                            load(mark.getList("Partner", Tag.TAG_COMPOUND)), mark.getLong("PartnerCents"));
                }
            }
        } catch (IOException | RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] unreadable player file while recovering a trade: {}", f, e);
        }
        return null;
    }

    /**
     * Toute garde sans séance ouverte (arrêt brutal) est réglée au courrier, d'après les fichiers des deux participants
     * ({@link TradeRecovery}). L'argent de celui dont le fichier porte l'échange est réglé à sa connexion ({@link EconomyService#touch}).
     */
    public void recover() {
        TradeEscrowData data = TradeEscrowData.get(server);
        for (UUID session : data.sessionIds()) {
            if (byPlayer.values().stream().anyMatch(s -> s.id().equals(session))) {
                continue;
            }
            Map<UUID, List<ItemStack>> escrow = data.remove(session);
            Map<UUID, TradeRecovery.Mark<ItemStack>> marks = new LinkedHashMap<>();
            for (UUID owner : escrow.keySet()) {
                TradeRecovery.Mark<ItemStack> mark = markOnDisk(owner, session);
                if (mark != null) {
                    marks.put(owner, mark);
                }
            }
            TradeRecovery.money(escrow.keySet(), marks).forEach((owner, cents) -> {
                EconomyService eco = EconomyService.get(server);
                if (cents > 0) {
                    eco.credit(owner, cents, TxType.TRADE, "trade:" + session + ":recovery");
                } else {
                    eco.debit(owner, Math.min(-cents, eco.balance(owner)), TxType.TRADE, "trade:" + session + ":recovery");
                }
            });
            TradeRecovery.plan(escrow, marks).forEach((owner, items) -> ExchangeDelivery.toMail(server, owner, items,
                    MailKind.SYSTEM, Texts.tr("exchange.trade.mail_interrupted"), "", 0));
        }
    }
}
