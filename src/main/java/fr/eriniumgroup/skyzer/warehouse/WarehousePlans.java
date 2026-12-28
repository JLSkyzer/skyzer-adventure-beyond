package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftStationBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.Purchases;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Planner;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Way;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.WayReader;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import net.minecraft.Util;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Cherche comment fabriquer un objet avec les machines et le stock d'un Entrepôt (S8.4). Le calcul se fait hors du fil du serveur,
 * sur des copies ; la réponse revient toujours dans ce fil.
 */
public final class WarehousePlans {

    /** Recettes trompeuses écartées avant d'abandonner : la grille donne parfois autre chose que ce que la recette annonce. */
    private static final int RETRIES = 6;

    private final MinecraftServer server;
    private CompletableFuture<WayReader.Book> book;
    /** Façons de la grille qui ne donnent pas ce qu'elles annoncent. */
    private final Set<Way<ItemKey>> wrong = new HashSet<>();

    WarehousePlans(MinecraftServer server) {
        this.server = server;
    }

    /** Les recettes ont changé : tout relire à la prochaine demande. */
    void forget() {
        book = null;
        wrong.clear();
    }

    /** Les recettes du serveur, traduites une seule fois. */
    CompletableFuture<WayReader.Book> book() {
        if (book == null) {
            List<Recipe<?>> all = List.copyOf(server.getRecipeManager().getRecipes());
            List<Machines.Entry> machines = Machines.entries();
            RegistryAccess access = server.registryAccess();
            book = CompletableFuture.supplyAsync(() -> {
                long t = System.nanoTime();
                WayReader.Book b = WayReader.read(all, machines, access);
                SkyzerBeyond.LOGGER.info("[skyzer_beyond] Warehouse: {} recipes read in {} ms: {}", all.size(), (System.nanoTime() - t) / 1_000_000, b.read());
                return b;
            }, Util.backgroundExecutor());
        }
        return book;
    }

    /** Machines que cet Entrepôt peut servir. */
    static Set<String> machines(WarehouseNet net) {
        return net.works.stream().filter(w -> !net.access(w.storeId()).isEmpty())
                .map(w -> w instanceof CouplerBlockEntity c ? c.paired() ? c.able() : List.<String>of() : w instanceof CraftStationBlockEntity ? List.of("") : List.<String>of()).flatMap(List::stream)
                .collect(Collectors.toSet());
    }

    /** Une machine qui ferait cet objet et que cet Entrepôt n'a pas ; {@code null} s'il en a déjà une, ou si aucune ne le fait. */
    @org.jetbrains.annotations.Nullable
    public String machineFor(WarehouseNet net, ItemKey k) {
        WayReader.Book b = book == null ? null : book.getNow(null);
        Set<String> have = machines(net);
        List<String> all = b == null ? List.of() : b.of(k).stream().map(Way::machine).distinct().toList();
        // la machine est là, mais froide : c'est le brûleur qui manque
        return all.isEmpty() || all.stream().anyMatch(have::contains) ? null : have.contains(Machines.cold(all.get(0))) ? "create:blaze_burner" : all.get(0);
    }

    /** Façons connues de faire cet objet ; vide tant que les recettes ne sont pas lues. */
    public List<Way<ItemKey>> ways(ItemKey k) {
        WayReader.Book b = book().getNow(null);
        return b == null ? List.of() : b.of(k);
    }

    /** La carte telle que la recette la connaît : ses vraies quantités, ses chances, et s'il lui faut du feu. */
    public Card<ItemKey> known(Card<ItemKey> c) {
        ItemKey goal = c.result().key();
        for (Way<ItemKey> w : c.grid() || c.smart() ? List.<Way<ItemKey>>of() : ways(goal)) {
            if (Machines.cold(w.machine()).equals(Machines.cold(c.machine())) && w.takes(c.needs())) {
                List<Card.Part<ItemKey>> out = new java.util.ArrayList<>(List.of(new Card.Part<>(goal, w.each(goal))));
                w.outputs().stream().filter(p -> !p.key().equals(goal)).limit(Card.GRID - 1).forEach(out::add);
                return new Card<>(w.machine(), c.inputs(), out, w.odds(goal));
            }
        }
        return c;
    }

    CompletableFuture<Planner.Plan<ItemKey>> plan(WarehouseNet net, ItemKey goal, long wanted, Map<ItemKey, Long> free, Set<ItemKey> banned) {
        return search(machines(net), goal, wanted, new HashMap<>(free), Set.copyOf(banned), RETRIES);
    }

    private CompletableFuture<Planner.Plan<ItemKey>> search(Set<String> machines, ItemKey goal, long wanted, Map<ItemKey, Long> free, Set<ItemKey> banned, int tries) {
        Set<Way<ItemKey>> refused = Set.copyOf(wrong);
        Set<ItemKey> sold = Purchases.sold(server);
        CompletableFuture<WayReader.Book> from = book();
        return from.thenApplyAsync(b -> new Planner<>(b::of, w -> machines.contains(w.machine()) && !refused.contains(w), banned,
                        k -> sold.contains(k) ? 0 : "minecraft".equals(ForgeRegistries.ITEMS.getKey(k.item()).getNamespace()) ? 1 : 2).plan(goal, wanted, free), Util.backgroundExecutor())
                .thenComposeAsync(p -> {
                    Planner.Plan<ItemKey> sure = sure(p, from.join());
                    return sure != null ? CompletableFuture.completedFuture(sure) : tries > 0 && from == book ? search(machines, goal, wanted, free, banned, tries - 1)
                            : CompletableFuture.completedFuture(new Planner.Plan<ItemKey>(List.of(), Map.of(), Map.of(), Planner.Outcome.NO_WAY));
                }, server);
    }

    /** Relit chaque étape de grille avec les vraies recettes ; {@code null} si l'une d'elles ment, et sa façon est écartée. */
    private Planner.Plan<ItemKey> sure(Planner.Plan<ItemKey> p, WayReader.Book b) {
        List<Planner.Step<ItemKey>> steps = new java.util.ArrayList<>();
        for (Planner.Step<ItemKey> s : p.steps()) {
            if (!s.card().grid()) {
                steps.add(s);
                continue;
            }
            Card<ItemKey> real = Cards.table(server.overworld(), s.card().inputs().stream().map(x -> x == null ? null : x.key()).toList());
            if (real == null || !real.result().equals(s.card().result())) {
                b.of(s.card().result().key()).stream().filter(w -> fits(w, s.card())).forEach(wrong::add);
                return null;
            }
            steps.add(new Planner.Step<>(real, s.runs()));
        }
        return new Planner.Plan<>(steps, p.taken(), p.missing(), p.outcome());
    }

    private static boolean fits(Way<ItemKey> w, Card<ItemKey> c) {
        if (!w.machine().isEmpty()) {
            return false;
        }
        for (int i = 0; i < Card.GRID; i++) {
            if ((w.inputs().get(i) == null) != (c.inputs().get(i) == null) || w.inputs().get(i) != null && !w.inputs().get(i).any().contains(c.inputs().get(i).key())) {
                return false;
            }
        }
        return true;
    }
}
