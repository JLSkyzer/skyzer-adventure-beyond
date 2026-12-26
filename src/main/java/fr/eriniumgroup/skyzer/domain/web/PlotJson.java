package fr.eriniumgroup.skyzer.domain.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainPlots;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.domain.UpkeepRules;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;

/** Une Parcelle telle que les écrans la montrent : au bailleur, à l'occupant, dans l'annuaire. */
public final class PlotJson {

    private PlotJson() {}

    /** Jours restants, arrondis au-dessus. */
    static long days(long until, long now) {
        return Math.max(0, (until - now + UpkeepRules.DAY - 1) / UpkeepRules.DAY);
    }

    static JsonObject of(ServerPlayer p, DomainService s, Domain d, Plot plot) {
        JsonObject j = new JsonObject();
        boolean mine = p.getUUID().equals(plot.holder());
        j.addProperty("id", plot.id().toString());
        j.addProperty("name", plot.name());
        j.add("land", WebJson.text(DomainService.title(d)));
        j.addProperty("dim", d.dim().location().toString());
        j.addProperty("x", plot.min().getX());
        j.addProperty("y", plot.min().getY());
        j.addProperty("z", plot.min().getZ());
        j.addProperty("sx", plot.max().getX() - plot.min().getX() + 1);
        j.addProperty("sy", plot.max().getY() - plot.min().getY() + 1);
        j.addProperty("sz", plot.max().getZ() - plot.min().getZ() + 1);
        j.addProperty("phase", plot.phase().name().toLowerCase(Locale.ROOT));
        j.addProperty("offer", plot.offer().name().toLowerCase(Locale.ROOT));
        j.addProperty("open", plot.open());
        j.addProperty("price", plot.price());
        j.addProperty("weeks", plot.weeks());
        j.addProperty("deposit", plot.deposit());
        j.addProperty("total", plot.toSign());
        j.addProperty("holder", plot.holderName());
        j.addProperty("mine", mine);
        j.addProperty("near", DomainPlots.near(p, d, plot));
        if (plot.phase() == Plot.Phase.LEASED) {
            j.addProperty("rent", plot.rent());
            j.addProperty("paidIn", days(plot.paidUntil(), s.clock()));
            j.addProperty("late", plot.paidUntil() <= s.clock());
            j.addProperty("endIn", days(plot.leaseEnd(), s.clock()));
            j.addProperty("renewable", plot.renewable());
        } else if (plot.phase() == Plot.Phase.GRACE) {
            j.addProperty("graceIn", days(plot.graceEnd(), s.clock()));
        }
        if (d.closing()) {
            j.addProperty("closingIn", days(d.evictAt(), s.clock()));
        }
        if (mine) {
            JsonArray g = new JsonArray();
            plot.guests().forEach((id, name) -> {
                JsonObject e = new JsonObject();
                e.addProperty("id", id.toString());
                e.addProperty("name", name);
                g.add(e);
            });
            j.add("guests", g);
        }
        return j;
    }

    /** Annonces ouvertes, de la moins chère à la plus chère ; on les lit de loin, on signe sur place. */
    public static JsonArray announcements(ServerPlayer p) {
        record Ad(Domain d, Plot plot) {}
        DomainService s = DomainService.get(p.server);
        List<Ad> ads = s.all().stream().filter(d -> !d.closing() && d.endsAt() == 0)
                .flatMap(d -> d.plots().values().stream().filter(Plot::open).map(x -> new Ad(d, x)))
                .sorted(java.util.Comparator.comparingLong(a -> a.plot().toSign())).limit(100).toList();
        JsonArray l = new JsonArray();
        ads.forEach(a -> l.add(of(p, s, a.d(), a.plot())));
        return l;
    }
}
