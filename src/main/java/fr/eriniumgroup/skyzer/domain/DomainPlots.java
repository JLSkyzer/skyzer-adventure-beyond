package fr.eriniumgroup.skyzer.domain;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Louer et vendre des Parcelles (E6). Aucune taxe : l'argent passe d'un compte à l'autre. Pendant un bail, le bailleur n'a
 * aucun droit ; à la fin, l'occupant garde sept jours pour vider ses conteneurs.
 */
public final class DomainPlots {

    public static final int NAME_MAX = 24;
    public static final int GUESTS_MAX = 16;
    /** On signe sur place, à quelques blocs près. */
    private static final double NEAR = 8;
    /** Le locataire est prévenu trois jours avant la fin. */
    private static final long END_WARNING = 3 * UpkeepRules.DAY;

    /** Une Parcelle et son Domaine. */
    public record Found(Domain domain, Plot plot) {}

    private DomainPlots() {}

    @Nullable
    public static Found find(DomainService s, UUID id) {
        for (Domain d : s.all()) {
            Plot p = d.plots.get(id);
            if (p != null) {
                return new Found(d, p);
            }
        }
        return null;
    }

    /** Parcelles que ce joueur occupe. */
    public static List<Found> heldBy(DomainService s, UUID player) {
        return s.all().stream().flatMap(d -> d.plots.values().stream().filter(p -> player.equals(p.holder)).map(p -> new Found(d, p))).toList();
    }

    public static boolean near(ServerPlayer p, Domain d, Plot plot) {
        return p.level().dimension() == d.dim && new AABB(plot.min, plot.max.offset(1, 1, 1)).inflate(NEAR).contains(p.position());
    }

    private static String clean(String name) {
        String n = name.replaceAll("[\\p{Cntrl}§]", "").strip();
        return n.substring(0, Math.min(NAME_MAX, n.length()));
    }

    // ---------------------------------------------------------------- bailleur

    public static DomainResult create(DomainService s, ServerPlayer p, Domain d, BlockPos a, BlockPos b, String name) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (d.plots.size() >= DomainConfig.maxPlots()) {
            return DomainResult.fail("too_many_plots", DomainConfig.maxPlots());
        }
        String n = clean(name);
        Plot plot = new Plot(UUID.randomUUID(), n.isEmpty() ? "N° " + (d.plots.size() + 1) : n, a, b);
        if (p.level().isOutsideBuildHeight(plot.min) || p.level().isOutsideBuildHeight(plot.max)
                || plot.max.getX() - plot.min.getX() > 512 || plot.max.getZ() - plot.min.getZ() > 512 || !d.chunks().containsAll(plot.chunks())) {
            return DomainResult.fail("plot_outside");
        }
        if (plot.contains(d.beacon)) {
            return DomainResult.fail("plot_beacon");
        }
        if (d.plots.values().stream().anyMatch(plot::overlaps)) {
            return DomainResult.fail("plot_overlap");
        }
        d.plots.put(plot.id, plot);
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("plot_created", plot.name);
    }

    public static DomainResult delete(DomainService s, ServerPlayer p, Domain d, Plot plot) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (plot.held()) {
            return DomainResult.fail("plot_taken");
        }
        d.plots.remove(plot.id);
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("plot_deleted", plot.name);
    }

    /** Une Parcelle libre s'offre par qui gère le Domaine ; une Parcelle vendue, par son propriétaire, et seulement à la vente. */
    public static DomainResult offer(DomainService s, ServerPlayer p, Domain d, Plot plot, Plot.Offer offer, long price, int weeks, long deposit) {
        boolean resale = plot.sold && p.getUUID().equals(plot.holder);
        if (!resale) {
            DomainResult no = s.refusal(p, d);
            if (no != null) {
                return no;
            }
            if (plot.held()) {
                return DomainResult.fail("plot_taken");
            }
        }
        if (!Guard.realPlayer(p) || resale && offer == Plot.Offer.RENT || price < 0 || price > Money.MAX_CENTS / 2 || deposit < 0
                || deposit > Money.MAX_CENTS / 2 || weeks < 1 || weeks > Plot.WEEKS_MAX) {
            return DomainResult.fail("bad_selection");
        }
        plot.offer = offer;
        plot.price = price;
        plot.weeks = weeks;
        plot.deposit = offer == Plot.Offer.RENT ? deposit : 0;
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok(offer == Plot.Offer.NONE ? "offer_removed" : "offer_set");
    }

    /** Le bailleur annonce que le bail ne sera pas prolongé : il court jusqu'à sa fin. */
    public static DomainResult renewable(DomainService s, ServerPlayer p, Domain d, Plot plot, boolean on) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (plot.phase() != Plot.Phase.LEASED) {
            return DomainResult.fail("bad_selection");
        }
        plot.renewable = on;
        if (!on) {
            mail(s, plot.holder, 0, "lease_not_renewed", plot.name);
        }
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("saved");
    }

    /** Prête une Parcelle libre : ni loyer ni terme. */
    public static DomainResult lend(DomainService s, ServerPlayer p, Domain d, Plot plot, GameProfile who) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (plot.held()) {
            return DomainResult.fail("plot_taken");
        }
        if (d.closing || d.endsAt != 0) {
            return DomainResult.fail("plot_closed");
        }
        if (DomainAccess.canManage(d, who.getId())) {
            return DomainResult.fail("own_plot");
        }
        plot.clear();
        plot.offer = Plot.Offer.NONE;
        plot.holder = who.getId();
        plot.holderName = who.getName();
        plot.lent = true;
        mail(s, plot.holder, 0, "plot_lent", plot.name, p.getGameProfile().getName(), plot.min.getX(), plot.min.getY(), plot.min.getZ());
        s.note(d, p, "plot_lend", plot.name, plot.holderName);
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("plot_lent", plot.name, plot.holderName);
    }

    /** Reprend une Parcelle prêtée : son occupant a sept jours pour la vider. */
    public static DomainResult takeBack(DomainService s, ServerPlayer p, Domain d, Plot plot) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (plot.phase() != Plot.Phase.LENT) {
            return DomainResult.fail("bad_selection");
        }
        grace(s, d, plot);
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("plot_taking_back", plot.name);
    }

    /** Le staff libère une Parcelle tout de suite : la caution est rendue, les blocs protégés repartent chez leur propriétaire. */
    public static DomainResult staffFree(DomainService s, Domain d, @Nullable Plot plot) {
        if (plot == null || !plot.held()) {
            return DomainResult.fail("plot_not_held");
        }
        mail(s, plot.holder, 0, "plot_staff_free", plot.name);
        s.mailManagers(d, "plot_staff_free", plot.name);
        free(s, d, plot);
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("plot_staff_freed", plot.name);
    }

    /** Le staff change l'occupant ; le bail, ou la vente, continue aux mêmes conditions. */
    public static DomainResult staffTransfer(DomainService s, Domain d, @Nullable Plot plot, GameProfile to) {
        if (plot == null || !plot.held()) {
            return DomainResult.fail("plot_not_held");
        }
        if (to.getId().equals(plot.holder)) {
            return DomainResult.fail("own_plot");
        }
        if (plot.held > 0) { // la caution était à l'ancien occupant
            mail(s, plot.holder, plot.held, "deposit_back", plot.name);
            plot.held = 0;
        }
        mail(s, plot.holder, 0, "plot_staff_moved", plot.name, to.getName());
        returns(s, d, plot);
        plot.guests.clear();
        plot.holder = to.getId();
        plot.holderName = to.getName();
        mail(s, plot.holder, 0, "plot_staff_yours", plot.name, plot.min.getX(), plot.min.getY(), plot.min.getZ());
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("plot_staff_given", plot.name, plot.holderName);
    }

    /** Ce que l'occupant d'une Parcelle y laisse d'incassable lui revient par le courrier. */
    private static void returns(DomainService s, Domain d, Plot plot) {
        s.returnLater(plot.holder, d, plot.chunks());
    }

    // ---------------------------------------------------------------- occupant

    /** @param expected total montré au joueur : une offre changée entre-temps ne se signe pas */
    public static DomainResult sign(DomainService s, ServerPlayer p, Domain d, Plot plot, Plot.Offer kind, long expected) {
        if (!Guard.realPlayer(p) || !plot.open() || d.closing || d.endsAt != 0) {
            return DomainResult.fail("plot_closed");
        }
        if (p.getUUID().equals(plot.holder) || !plot.sold && DomainAccess.canManage(d, p.getUUID())) {
            return DomainResult.fail("own_plot");
        }
        if (!near(p, d, plot)) {
            return DomainResult.fail("sign_there");
        }
        if (plot.offer != kind || plot.toSign() != expected) {
            return DomainResult.fail("price_changed");
        }
        EconomyService eco = EconomyService.get(p.server);
        UUID me = p.getUUID();
        String name = p.getGameProfile().getName();
        if (eco.balance(me) < plot.toSign()) {
            return DomainResult.fail("too_poor");
        }
        boolean rent = kind == Plot.Offer.RENT;
        long deposit = rent ? plot.deposit : 0;
        if (deposit > 0 && !eco.debit(me, deposit, TxType.DOMAIN, "domain:deposit").ok()) {
            return DomainResult.fail("too_poor");
        }
        DomainOwner seller = plot.sold ? DomainOwner.player(plot.holder) : d.owner;
        if (!s.move(me, seller, plot.price, rent ? "rent" : "sale", name)) {
            if (deposit > 0) {
                eco.credit(me, deposit, TxType.DOMAIN, "domain:deposit");
            }
            return DomainResult.fail("refund_failed");
        }
        if (plot.sold) {
            returns(s, d, plot);
            mail(s, plot.holder, 0, "plot_sold", plot.name, name, Money.format(plot.price, java.util.Locale.FRANCE));
        } else {
            s.mailManagers(d, rent ? "plot_rented" : "plot_sold", plot.name, name, Money.format(plot.price, java.util.Locale.FRANCE));
        }
        long price = plot.price;
        plot.clear();
        plot.holder = me;
        plot.holderName = name;
        if (rent) {
            plot.rent = price;
            plot.leaseWeeks = plot.weeks;
            plot.held = deposit;
            plot.paidUntil = s.clock() + UpkeepRules.WEEK;
            plot.leaseEnd = s.clock() + plot.weeks * UpkeepRules.WEEK;
        } else {
            plot.sold = true;
            plot.offer = Plot.Offer.NONE;
        }
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok(rent ? "leased" : "plot_bought", plot.name);
    }

    @Nullable
    private static DomainResult notHolder(ServerPlayer p, Plot plot) {
        return Guard.realPlayer(p) && p.getUUID().equals(plot.holder) && plot.graceEnd == 0 ? null : DomainResult.fail("no_right");
    }

    /** Prolonge le bail d'une durée égale à celle signée. */
    public static DomainResult extend(DomainService s, ServerPlayer p, Domain d, Plot plot) {
        DomainResult no = notHolder(p, plot);
        if (no != null || plot.sold || plot.lent) {
            return no != null ? no : DomainResult.fail("bad_selection");
        }
        long end = plot.leaseEnd + plot.leaseWeeks * UpkeepRules.WEEK;
        if (!plot.renewable || d.closing || end > s.clock() + Plot.WEEKS_MAX * UpkeepRules.WEEK) {
            return DomainResult.fail("no_renewal");
        }
        plot.leaseEnd = end;
        plot.endWarned = false;
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("extended", plot.leaseWeeks);
    }

    public static DomainResult guest(DomainService s, ServerPlayer p, Domain d, Plot plot, GameProfile who, boolean on) {
        DomainResult no = notHolder(p, plot);
        if (no != null) {
            return no;
        }
        if (on && (plot.guests.size() >= GUESTS_MAX || who.getId().equals(plot.holder))) {
            return DomainResult.fail("too_many_grants", GUESTS_MAX);
        }
        if (on) {
            plot.guests.put(who.getId(), who.getName());
        } else {
            plot.guests.remove(who.getId());
        }
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok(on ? "granted" : "revoked", who.getName());
    }

    /** Un locataire rend les clés, avec ses sept jours ; un propriétaire rend la Parcelle au Domaine. */
    public static DomainResult leave(DomainService s, ServerPlayer p, Domain d, Plot plot) {
        DomainResult no = notHolder(p, plot);
        if (no != null) {
            return no;
        }
        if (plot.sold) {
            returns(s, d, plot);
            plot.clear();
            plot.offer = Plot.Offer.NONE;
        } else {
            grace(s, d, plot);
        }
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("plot_left", plot.name);
    }

    // ---------------------------------------------------------------- le temps

    static void tick(DomainService s, Domain d) {
        for (Plot plot : List.copyOf(d.plots.values())) {
            if (plot.phase() == Plot.Phase.LEASED && !plot.endWarned && plot.leaseEnd - s.clock() <= END_WARNING) {
                plot.endWarned = true;
                mail(s, plot.holder, 0, plot.renewable && !d.closing ? "lease_ending" : "lease_ending_last", plot.name, Math.max(1, (plot.leaseEnd - s.clock() + UpkeepRules.DAY - 1) / UpkeepRules.DAY));
                s.dirty();
            }
            boolean again = true;
            while (again) {
                again = false;
                switch (plot.next(s.clock())) {
                    case RENT_DUE -> again = rent(s, d, plot);
                    case END_UNPAID -> {
                        // la caution couvre le loyer manqué, le reste revient au locataire
                        long due = Math.min(plot.held, plot.rent);
                        plot.held -= due;
                        if (!s.refund(d.owner, due, "rent", plot.holderName)) {
                            plot.held += due;
                        }
                        grace(s, d, plot);
                        s.changed(d, DomainEvent.Kind.CHANGED);
                    }
                    case END_LEASE -> {
                        grace(s, d, plot);
                        s.changed(d, DomainEvent.Kind.CHANGED);
                    }
                    case GRACE_OVER -> {
                        free(s, d, plot);
                        s.changed(d, DomainEvent.Kind.CHANGED);
                    }
                    case NONE -> {
                    }
                }
            }
        }
    }

    /** @return vrai si la semaine est réglée */
    private static boolean rent(DomainService s, Domain d, Plot plot) {
        if (EconomyService.get(s.server()).balance(plot.holder) >= plot.rent) {
            // un bailleur au solde plein ne reçoit rien : ce n'est pas la faute du locataire, sa semaine est bonne
            s.move(plot.holder, d.owner, plot.rent, "rent", plot.holderName);
            plot.paidUntil += UpkeepRules.WEEK;
            plot.lateWarned = false;
            s.dirty();
            return true;
        }
        if (!plot.lateWarned) {
            plot.lateWarned = true;
            mail(s, plot.holder, 0, "rent_late", plot.name, Money.format(plot.rent, java.util.Locale.FRANCE));
            s.dirty();
        }
        return false;
    }

    private static void grace(DomainService s, Domain d, Plot plot) {
        plot.graceEnd = s.clock() + Plot.GRACE;
        plot.guests.clear();
        mail(s, plot.holder, 0, plot.lent ? "loan_over" : "lease_over", plot.name, Plot.GRACE / UpkeepRules.DAY, plot.min.getX(), plot.min.getY(), plot.min.getZ());
        s.mailManagers(d, plot.lent ? "loan_over_owner" : "lease_over_owner", plot.name, plot.holderName);
    }

    /** Rend la caution et libère la Parcelle ; l'offre du bailleur reste. */
    static void free(DomainService s, Domain d, Plot plot) {
        returns(s, d, plot);
        if (plot.held > 0) {
            mail(s, plot.holder, plot.held, "deposit_back", plot.name);
        }
        if (plot.sold) {
            plot.offer = Plot.Offer.NONE;
        }
        plot.clear();
    }

    /** Le Domaine s'en va : quatorze jours pour partir. */
    static void warnHolders(DomainService s, Domain d) {
        d.plots.values().stream().filter(Plot::held).forEach(p -> mail(s, p.holder, 0, "plot_evicted", p.name,
                DomainUpkeep.EVICTION / UpkeepRules.DAY, p.min.getX(), p.min.getY(), p.min.getZ()));
    }

    private static void mail(DomainService s, UUID to, long cents, String key, Object... args) {
        MailService.get(s.server()).deliver(to, Mail.create(MailKind.SYSTEM, Texts.tr("domain.mail.sender").getString(), Texts.tr("domain.mail." + key, args), "", List.of(), cents));
    }
}
