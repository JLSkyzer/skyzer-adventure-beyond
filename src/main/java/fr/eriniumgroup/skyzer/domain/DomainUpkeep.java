package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.domain.UpkeepRules.Stage;
import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Entretien et inactivité (E4.4, E4.5). Une fois par minute de serveur allumé. */
public final class DomainUpkeep {

    /** Ce qu'ont les occupants d'une Parcelle quand la terre s'en va. */
    static final long EVICTION = 14 * UpkeepRules.DAY;

    private DomainUpkeep() {}

    static void tick(DomainService s, Domain d) {
        inactivity(s, d);
        if (s.byId(d.id).isEmpty()) {
            return;
        }
        long clock = s.clock();
        if (d.bought.isEmpty()) {
            d.paidUntil = 0;
            settle(s, d, Stage.PAID);
            return;
        }
        if (!s.upkeepOn()) {
            // remis en marche, il laisse une semaine à tout le monde
            d.paidUntil = Math.max(d.paidUntil, clock + UpkeepRules.WEEK);
            settle(s, d, Stage.PAID);
            return;
        }
        if (d.paidUntil == 0) {
            d.paidUntil = clock + UpkeepRules.WEEK;
        }
        while (d.paidUntil <= clock && s.pay(d.owner, s.weekly(d), "upkeep", "")) {
            d.paidUntil += UpkeepRules.WEEK;
            d.upkeepWarned = false;
            s.dirty();
        }
        // deux jours avant, et seulement si le compte n'y suffit pas
        if (!d.upkeepWarned && d.paidUntil > clock && d.paidUntil - clock <= 2 * UpkeepRules.DAY && s.balance(d.owner) < s.weekly(d)) {
            d.upkeepWarned = true;
            s.mailManagers(d, "upkeep_soon", Money.format(s.weekly(d), java.util.Locale.FRANCE), Math.max(1, (d.paidUntil - clock + UpkeepRules.DAY - 1) / UpkeepRules.DAY));
            s.dirty();
        }
        settle(s, d, UpkeepRules.stage(clock, d.paidUntil));
        if (d.stage == Stage.SHRINKING && clock - d.lastShrink >= UpkeepRules.DAY) {
            shrink(s, d);
        }
    }

    private static void settle(DomainService s, Domain d, Stage now) {
        Stage before = d.stage;
        if (now == before) {
            return;
        }
        d.stage = now;
        if (now != Stage.SHRINKING) {
            d.evictAt = 0;
        }
        String money = Money.format(s.weekly(d), java.util.Locale.FRANCE);
        switch (now) {
            case PAID -> s.mailManagers(d, "upkeep_ok");
            case WARNED -> s.mailManagers(d, "upkeep_late", money);
            case SUSPENDED -> s.mailManagers(d, "upkeep_suspended", money);
            case SHRINKING -> s.mailManagers(d, "upkeep_shrinking", money);
        }
        s.changed(d, DomainEvent.Kind.CHANGED);
    }

    /** Dernier chunk acheté que l'on peut rendre sans couper le Domaine en deux ; les Parcelles prises passent en dernier. */
    @Nullable
    private static Long victim(Domain d, boolean evenHeld) {
        List<Long> order = new ArrayList<>(d.bought.keySet());
        Collections.reverse(order);
        for (long c : order) {
            if ((evenHeld || !d.heldPlotIn(c)) && DomainRules.canRelease(d.chunks(), Set.of(c), d.beaconChunk())) {
                return c;
            }
        }
        return null;
    }

    private static void shrink(DomainService s, Domain d) {
        long clock = s.clock();
        Long victim = victim(d, false);
        if (victim == null) {
            if (d.evictAt == 0) {
                d.evictAt = clock + EVICTION;
                DomainPlots.warnHolders(s, d);
                s.dirty();
            }
            if (clock < d.evictAt) {
                return;
            }
            victim = victim(d, true);
        }
        if (victim != null) {
            long c = victim;
            d.plots.values().stream().filter(p -> p.held() && p.chunks().contains(c)).toList().forEach(p -> DomainPlots.free(s, d, p));
            d.bought.remove(c);
            d.lastShrink = clock;
            d.dropOutside();
            s.changed(d, DomainEvent.Kind.CHANGED);
        }
    }

    /** Rend tout ce qui ne porte pas de Parcelle prise. */
    static void shrinkToPlots(Domain d) {
        for (Long c = victim(d, false); c != null; c = victim(d, false)) {
            d.bought.remove(c);
        }
        d.dropOutside();
    }

    private static void inactivity(DomainService s, Domain d) {
        long clock = s.clock();
        if (d.lastSeen == 0 || s.anyOnline(d.owner)) {
            d.lastSeen = clock;
            d.idleWarned = 0;
            return;
        }
        int days = DomainConfig.inactiveDays();
        if (days <= 0 || d.closing) {
            return;
        }
        long left = days * UpkeepRules.DAY - (clock - d.lastSeen);
        int warn = left <= UpkeepRules.DAY ? 2 : left <= UpkeepRules.WEEK ? 1 : 0;
        if (left <= 0) {
            s.mailManagers(d, "ended", d.beacon.getX(), d.beacon.getZ());
            s.dissolve(d, "inactif");
        } else if (warn > d.idleWarned) {
            d.idleWarned = warn;
            s.mailManagers(d, "inactive", Math.max(1, left / UpkeepRules.DAY));
            s.dirty();
        }
    }

    /** @param expected total montré au joueur */
    public static DomainResult payAhead(DomainService s, ServerPlayer p, Domain d, int weeks, long expected) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (!s.upkeepOn() || d.bought.isEmpty()) {
            return DomainResult.fail("no_upkeep");
        }
        if (weeks < 1 || weeks > UpkeepRules.payable(s.clock(), d.paidUntil)) {
            return DomainResult.fail("too_far", UpkeepRules.AHEAD_WEEKS);
        }
        long total = s.weekly(d) * weeks;
        if (total != expected) {
            return DomainResult.fail("price_changed");
        }
        if (!s.pay(d.owner, total, "upkeep", p.getGameProfile().getName())) {
            return DomainResult.fail(d.owner.crew() ? "vault_poor" : "too_poor");
        }
        d.paidUntil += weeks * UpkeepRules.WEEK;
        d.upkeepWarned = false;
        s.dirty();
        settle(s, d, UpkeepRules.stage(s.clock(), d.paidUntil));
        return DomainResult.ok("paid_ahead", weeks);
    }
}
