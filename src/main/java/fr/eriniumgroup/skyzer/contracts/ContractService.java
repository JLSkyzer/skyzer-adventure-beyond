package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategories;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategory;
import fr.eriniumgroup.skyzer.contracts.category.DrawContext;
import fr.eriniumgroup.skyzer.contracts.category.OrdersCategory;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.draw.RerollPricing;
import fr.eriniumgroup.skyzer.contracts.draw.ResetClock;
import fr.eriniumgroup.skyzer.contracts.draw.RewardScale;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.model.*;
import fr.eriniumgroup.skyzer.contracts.reward.ContractPay;
import fr.eriniumgroup.skyzer.contracts.tracking.ExploreTicker;
import fr.eriniumgroup.skyzer.contracts.reward.ReputationReward;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.progress.ActProvider;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.economy.reward.EclatsReward;
import fr.eriniumgroup.skyzer.economy.reward.ItemDelivery;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import fr.eriniumgroup.skyzer.economy.reward.XpReward;
import fr.eriniumgroup.skyzer.mail.MailKind;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

import java.time.Clock;
import java.util.*;
import java.util.function.BiConsumer;

/**
 * Les Contrats des joueurs. Tout passe par le thread serveur. Un Contrat est marqué rempli (et la donnée salie)
 * avant que ses récompenses soient données : il ne paie jamais deux fois.
 */
public final class ContractService {

    private record Signature(long daily, long weekly, int pools, int generation) {}

    private static final Map<UUID, Signature> SEEN = new HashMap<>();
    private static final List<BiConsumer<ServerPlayer, Collection<UUID>>> LISTENERS = new ArrayList<>();
    private static final List<BiConsumer<ServerPlayer, Contract>> COMPLETIONS = new ArrayList<>();
    private static Clock clock = Clock.systemUTC();

    private final MinecraftServer server;
    private final ContractsData data;

    private ContractService(MinecraftServer server) {
        this.server = server;
        this.data = ContractsData.get(server);
    }

    public static ContractService get(MinecraftServer server) {
        return new ContractService(server);
    }

    /** Prévenu quand les Contrats d'un joueur changent (identifiants touchés). */
    public static void addListener(BiConsumer<ServerPlayer, Collection<UUID>> listener) {
        LISTENERS.add(listener);
    }

    public static void addCompletionListener(BiConsumer<ServerPlayer, Contract> listener) {
        COMPLETIONS.add(listener);
    }

    public static void setClockForTest(Clock forced) {
        clock = forced == null ? Clock.systemUTC() : forced;
        SEEN.clear();
    }

    /** Oublie la mémoire de séance (arrêt du serveur). */
    public static void reset() {
        SEEN.clear();
        REMINDED.clear();
        clock = Clock.systemUTC();
    }

    private long key(ContractPeriod p) {
        ResetClock c = ContractsConfig.clock();
        return c.periodKey(p, clock.instant());
    }

    /** Contrats en cours du joueur ; renouvelle les périodes échues et remplit les emplacements vides. */
    public List<Contract> contractsOf(ServerPlayer p) {
        if (!Guard.realPlayer(p)) {
            return List.of();
        }
        if (ContractsConfig.enabled()) {
            refresh(p);
        }
        ContractsData.Entry e = data.players.get(p.getUUID());
        return e == null ? List.of() : List.copyOf(e.contracts);
    }

    /** Comme {@link #contractsOf}, mais sans rien refaire si rien n'a changé (chemins d'événements fréquents). */
    private ContractsData.Entry current(ServerPlayer p) {
        Signature now = signature();
        if (!now.equals(SEEN.get(p.getUUID()))) {
            refresh(p);
        }
        return data.players.get(p.getUUID());
    }

    private Signature signature() {
        return new Signature(key(ContractPeriod.DAILY), key(ContractPeriod.WEEKLY),
                System.identityHashCode(ContractPoolCache.pools()), ContractsFiles.generation());
    }

    private void refresh(ServerPlayer p) {
        UUID id = p.getUUID();
        Signature now = signature();
        ContractsData.Entry e = data.players.get(id);
        List<UUID> touched = new ArrayList<>();
        Signature before = SEEN.get(id);
        boolean created = e == null;
        if (created) {
            e = new ContractsData.Entry();
            e.dailyKey = now.daily();
            e.weeklyKey = now.weekly();
        } else {
            // les clés ne reculent jamais : une horloge reculée ne redistribue rien
            if (now.daily() > e.dailyKey) {
                e.dailyKey = now.daily();
                e.rerollsToday = 0;
                expire(e, ContractPeriod.DAILY, now.daily(), touched);
                data.setDirty();
            }
            if (now.weekly() > e.weeklyKey) {
                e.weeklyKey = now.weekly();
                e.completedWeek = 0;
                e.weekPoints = 0;
                expire(e, ContractPeriod.WEEKLY, now.weekly(), touched);
                data.setDirty();
            }
        }
        fill(p, e, touched);
        if (created) {
            if (e.contracts.isEmpty()) {
                SEEN.put(id, now);
                return; // rien à retenir tant que rien n'a pu être tiré
            }
            data.players.put(id, e);
            data.setDirty();
        }
        String name = p.getGameProfile().getName();
        if (!name.equals(e.name)) {
            e.name = name;
            data.setDirty();
        }
        SEEN.put(id, now);
        if (!touched.isEmpty()) {
            changed(p, touched);
        }
        // déjà suivi pendant cette séance : la période vient de tourner sous ses yeux
        if (before != null && !e.contracts.isEmpty() && (now.daily() > before.daily() || now.weekly() > before.weekly())) {
            p.sendSystemMessage(Texts.tr(now.weekly() > before.weekly() ? "contracts.renewed.week" : "contracts.renewed.day"));
        }
    }

    /** Le joueur s'en va : à son retour, le rappel de connexion suffit. */
    public static void left(UUID player) {
        SEEN.remove(player);
        REMINDED.remove(player);
    }

    private static final Map<UUID, Set<UUID>> REMINDED = new HashMap<>();

    /** Une fois par livraison commencée, quand il reste moins de {@code minutes} avant son renouvellement. */
    public void remind(ServerPlayer p, int minutes) {
        ContractsData.Entry e = data.players.get(p.getUUID());
        if (e == null || minutes <= 0) {
            return;
        }
        java.time.Instant now = clock.instant();
        ResetClock c = ContractsConfig.clock();
        for (Contract x : e.contracts) {
            if (x.completed || x.type != ContractType.DELIVERY || x.progress <= 0) {
                continue;
            }
            long left = java.time.Duration.between(now, c.nextReset(x.period, now).toInstant()).toMinutes() + 1;
            if (left <= minutes && REMINDED.computeIfAbsent(p.getUUID(), k -> new HashSet<>()).add(x.id)) {
                p.sendSystemMessage(Texts.tr("contracts.ending", left, ContractTargets.name(x.kind, x.target),
                        x.progress, x.required));
            }
        }
    }

    private static void expire(ContractsData.Entry e, ContractPeriod period, long key, List<UUID> touched) {
        e.contracts.removeIf(c -> {
            boolean old = c.period == period && c.periodKey < key;
            if (old) {
                touched.add(c.id);
            }
            return old;
        });
    }

    private void fill(ServerPlayer p, ContractsData.Entry e, List<UUID> touched) {
        ContractPools pools = ContractPoolCache.pools();
        if (pools == ContractPools.EMPTY) {
            return;
        }
        int act = 0;
        for (ContractCategory category : ContractCategories.all()) {
            try {
                if (!category.unlocked(p)) {
                    continue;
                }
                for (ContractPeriod period : ContractPeriod.values()) {
                    int count = category.count(period);
                    for (int slot = 0; slot < count; slot++) {
                        if (has(e, category.id(), period, slot)) {
                            continue;
                        }
                        if (act == 0) {
                            act = ActProvider.currentAct(server, p.getUUID());
                        }
                        long periodKey = period == ContractPeriod.DAILY ? e.dailyKey : e.weeklyKey;
                        Optional<Contract> drawn = draw(p, category, period, slot,
                                category.order(period, slot, periodKey), act, targets(e, period), periodKey);
                        if (drawn.isPresent()) {
                            e.contracts.add(drawn.get());
                            touched.add(drawn.get().id);
                            data.setDirty();
                        }
                    }
                }
            } catch (RuntimeException ex) {
                SkyzerBeyond.LOGGER.error("[Contracts] draw of category {} failed", category.id(), ex);
            }
        }
    }

    private static boolean has(ContractsData.Entry e, String category, ContractPeriod period, int slot) {
        return e.contracts.stream().anyMatch(c -> c.period == period && c.slot == slot && c.category.equals(category));
    }

    private static Set<String> targets(ContractsData.Entry e, ContractPeriod period) {
        Set<String> out = new HashSet<>();
        e.contracts.stream().filter(c -> c.period == period).forEach(c -> out.add(c.target));
        return out;
    }

    private Optional<Contract> draw(ServerPlayer p, ContractCategory category, ContractPeriod period, int slot,
                                    SkyzerOrder order, int act, Set<String> exclude, long periodKey) {
        Random random = new Random();
        Set<String> excluded = new HashSet<>(exclude);
        excluded.addAll(ExploreTicker.here(p));
        return category.draw(new DrawContext(p.getUUID(), act, period, order, excluded, random, ContractPoolCache.pools()))
                .map(d -> new Contract(UUID.randomUUID(), category.id(), slot, d, periodKey,
                        rewards(category.id(), d, random)));
    }

    private List<Reward> rewards(String category, ContractDraft d, Random random) {
        ContractsFiles.Loaded files = ContractsFiles.get();
        RewardScale.Entry scale = files.rewards().lookup(category, d.order(), d.type(), d.difficulty(), d.period());
        List<Reward> out = new ArrayList<>();
        if (scale.eclats() > 0) {
            out.add(new EclatsReward(ContractPay.eclats(server, files.rewards(), d, scale.eclats())));
        }
        if (scale.xp() > 0) {
            out.add(new XpReward(scale.xp(), 0));
        }
        if (scale.reputation() > 0) {
            out.add(new ReputationReward(d.order().id(), scale.reputation()));
        }
        out.addAll(files.rewardPools().roll(d.order(), files.rewards().poolRolls(d.period()), random));
        return out;
    }

    // --- progression -----------------------------------------------------------------------------------------

    /** Prévenu de chaque avancée possible d'un vrai joueur vivant, qu'il ait ou non un Contrat dessus. */
    public interface ProgressListener {
        void progress(ServerPlayer p, ContractType type, TargetKind kind, String target, long delta);
    }

    private static final List<ProgressListener> PROGRESS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addProgressListener(ProgressListener listener) {
        PROGRESS.add(listener);
    }

    /** Avance les Contrats du joueur qui visent exactement cette cible. */
    public void addProgress(ServerPlayer p, ContractType type, TargetKind kind, String target, long delta) {
        // un mort (flèche encore en vol) ne progresse pas : la récompense tomberait dans un inventaire déjà vidé
        if (delta <= 0 || !ContractsConfig.enabled() || !Guard.realPlayer(p) || !p.isAlive()) {
            return;
        }
        PROGRESS.forEach(l -> l.progress(p, type, kind, target, delta));
        ContractsData.Entry e = current(p);
        if (e == null) {
            return;
        }
        List<UUID> touched = new ArrayList<>();
        // copie : une récompense peut relancer un événement qui rappelle cette méthode
        for (Contract c : List.copyOf(e.contracts)) {
            if (c.completed || c.type != type || c.kind != kind || !c.target.equals(target)) {
                continue;
            }
            c.progress = Math.min(c.required, c.progress + Math.min(delta, c.required));
            data.setDirty();
            touched.add(c.id);
            if (c.progress >= c.required) {
                complete(p, e, c);
            }
        }
        if (!touched.isEmpty()) {
            changed(p, touched);
        }
    }

    /** Livre à un Contrat les objets qu'il lui manque, pris dans l'inventaire ; rend le nombre consommé. */
    public int deliver(ServerPlayer p, UUID contractId) {
        if (!ContractsConfig.enabled() || !Guard.realPlayer(p) || !p.isAlive() || p.isSpectator()) {
            return 0;
        }
        ContractsData.Entry e = current(p);
        Contract c = e == null ? null : find(e, contractId);
        if (c == null || c.completed || c.type != ContractType.DELIVERY) {
            return 0;
        }
        long taken = takeDeliverable(p, c.target, c.required - c.progress);
        if (taken == 0) {
            return 0;
        }
        c.progress += taken;
        data.setDirty();
        if (c.progress >= c.required) {
            complete(p, e, c);
        }
        changed(p, List.of(c.id));
        return (int) taken;
    }

    /** Compte des objets apportés autrement que par l'inventaire ; rend le nombre accepté, que l'appelant doit retirer. */
    public long credit(ServerPlayer p, UUID contractId, long n) {
        if (n <= 0 || !ContractsConfig.enabled() || !Guard.realPlayer(p) || !p.isAlive()) {
            return 0;
        }
        ContractsData.Entry e = current(p);
        Contract c = e == null ? null : find(e, contractId);
        if (c == null || c.completed || c.type != ContractType.DELIVERY) {
            return 0;
        }
        long taken = Math.min(n, c.required - c.progress);
        c.progress += taken;
        data.setDirty();
        if (c.progress >= c.required) {
            complete(p, e, c);
        }
        changed(p, List.of(c.id));
        return taken;
    }

    /** Prend dans l'inventaire jusqu'à {@code missing} objets livrables de cet identifiant ; rend le nombre pris. */
    public static long takeDeliverable(ServerPlayer p, String target, long missing) {
        Inventory inv = p.getInventory();
        long taken = 0;
        for (int i = 0; i < inv.getContainerSize() && taken < missing; i++) {
            // l'armure portée (36 à 39) n'est jamais prise
            if (i >= Inventory.INVENTORY_SIZE && i < Inventory.INVENTORY_SIZE + 4) {
                continue;
            }
            ItemStack stack = inv.getItem(i);
            if (!deliverable(stack, target)) {
                continue;
            }
            int n = (int) Math.min(stack.getCount(), missing - taken);
            stack.shrink(n);
            taken += n;
        }
        if (taken > 0) {
            inv.setChanged();
            p.containerMenu.broadcastChanges();
        }
        return taken;
    }

    /** Clés sans valeur : leur présence ne change pas l'objet ({@code Damage} n'est ici jamais que 0). */
    private static final Set<String> HARMLESS_TAGS = Set.of("Damage", "RepairCost");

    /**
     * Seul un objet tel qu'il sort neuf du jeu est pris : ni abîmé, ni enchanté, ni renommé, sans autre donnée
     * (livre enchanté, potion, cellule ou réservoir rempli…). Un Contrat ne vise que l'identifiant : on ne détruit
     * jamais un objet qui porte autre chose.
     */
    public static boolean deliverable(ItemStack s, String itemId) {
        if (s.isEmpty() || !BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(itemId)) {
            return false;
        }
        if (s.isDamaged() || s.isEnchanted() || s.hasCustomHoverName()) {
            return false;
        }
        ItemStack fresh = s.getItem().getDefaultInstance();
        CompoundTag data = meaningful(s.getTag());
        if (!data.isEmpty() && !data.equals(meaningful(fresh.getTag()))) {
            return false;
        }
        if (!s.areCapsCompatible(fresh)) {
            return false;
        }
        return s.getCapability(ForgeCapabilities.ITEM_HANDLER).map(h -> {
            for (int i = 0; i < h.getSlots(); i++) {
                if (!h.getStackInSlot(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }).orElse(true);
    }

    private static CompoundTag meaningful(CompoundTag tag) {
        CompoundTag out = tag == null ? new CompoundTag() : tag.copy();
        HARMLESS_TAGS.forEach(out::remove);
        return out;
    }

    private void complete(ServerPlayer p, ContractsData.Entry e, Contract c) {
        if (c.completed) {
            return;
        }
        c.completed = true;
        e.completedWeek++;
        e.completedTotal++;
        e.weekPoints += c.difficulty.points();
        e.totalPoints += c.difficulty.points();
        e.lastDone = clock.millis();
        data.setDirty();
        List<Reward> given = new ArrayList<>();
        for (Reward r : c.rewards) {
            if (r.available(server)) {
                given.add(r);
            } else {
                SkyzerBeyond.LOGGER.warn("[Contracts] reward no longer available ({}) for {}", r.type(), e.name);
            }
        }
        RewardGranter.grant(p, given, "contracts:" + c.id);
        COMPLETIONS.forEach(l -> l.accept(p, c));
    }

    /** Contrats connus du joueur, sans renouvellement ni tirage. */
    public List<Contract> listOf(UUID player) {
        ContractsData.Entry e = data.players.get(player);
        return e == null ? List.of() : List.copyOf(e.contracts);
    }

    /** Nombre d'objets de l'inventaire que ce Contrat accepterait. */
    public int countDeliverable(ServerPlayer p, Contract c) {
        if (c.completed || c.type != ContractType.DELIVERY) {
            return 0;
        }
        Inventory inv = p.getInventory();
        long n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            boolean armor = i >= Inventory.INVENTORY_SIZE && i < Inventory.INVENTORY_SIZE + 4;
            if (!armor && deliverable(inv.getItem(i), c.target)) {
                n += inv.getItem(i).getCount();
            }
        }
        return (int) Math.min(n, c.required - c.progress);
    }

    // --- reroll ----------------------------------------------------------------------------------------------

    public long nextRerollPrice(UUID player) {
        ContractsData.Entry e = data.players.get(player);
        int done = e == null || key(ContractPeriod.DAILY) > e.dailyKey ? 0 : e.rerollsToday;
        return ContractsConfig.pricing().priceOf(done);
    }

    public RerollResult reroll(ServerPlayer p, UUID contractId) {
        if (!ContractsConfig.enabled() || !Guard.realPlayer(p)) {
            return RerollResult.UNKNOWN;
        }
        ContractsData.Entry e = current(p);
        Contract old = e == null ? null : find(e, contractId);
        if (old == null) {
            return RerollResult.UNKNOWN;
        }
        if (old.completed) {
            return RerollResult.COMPLETED;
        }
        if (old.type == ContractType.DELIVERY && old.progress > 0) {
            return RerollResult.STARTED; // les objets déjà livrés seraient perdus
        }
        ContractCategory category = ContractCategories.all().stream().filter(c -> c.id().equals(old.category))
                .findFirst().orElse(null);
        if (category == null || !category.unlocked(p)) {
            return RerollResult.UNKNOWN;
        }
        // le tirage d'abord : on ne fait pas payer un échange impossible
        Optional<Contract> drawn = draw(p, category, old.period, old.slot,
                old.order, ActProvider.currentAct(server, p.getUUID()), targets(e, old.period), old.periodKey);
        if (drawn.isEmpty()) {
            return RerollResult.NO_ALTERNATIVE;
        }
        RerollPricing pricing = ContractsConfig.pricing();
        long price = pricing.priceOf(e.rerollsToday);
        if (price > 0 && !EconomyService.get(server)
                .destroy(p.getUUID(), price, TxType.FEE, "contracts:reroll:" + old.id).ok()) {
            return RerollResult.INSUFFICIENT_FUNDS;
        }
        e.contracts.set(e.contracts.indexOf(old), drawn.get());
        e.rerollsToday++;
        data.setDirty();
        changed(p, List.of(old.id, drawn.get().id));
        return price > 0 ? RerollResult.OK_PAID : RerollResult.OK_FREE;
    }

    // --- staff -----------------------------------------------------------------------------------------------

    /** Remplace un Contrat, sans rien faire payer ; ce qui a été livré est rendu. */
    public boolean replaceForStaff(ServerPlayer p, UUID contractId) {
        ContractsData.Entry e = current(p);
        Contract old = e == null ? null : find(e, contractId);
        ContractCategory category = old == null ? null : ContractCategories.all().stream()
                .filter(c -> c.id().equals(old.category)).findFirst().orElse(null);
        Optional<Contract> drawn = category == null ? Optional.empty() : draw(p, category, old.period, old.slot,
                old.order, ActProvider.currentAct(server, p.getUUID()), targets(e, old.period), old.periodKey);
        if (drawn.isEmpty()) {
            return false;
        }
        e.contracts.set(e.contracts.indexOf(old), drawn.get());
        data.setDirty();
        changed(p, List.of(old.id, drawn.get().id));
        giveBack(p, old);
        return true;
    }

    /** Retire tous les Contrats en cours et en tire de nouveaux ; les totaux du joueur ne bougent pas. */
    public void resetForStaff(ServerPlayer p) {
        ContractsData.Entry e = current(p);
        if (e == null) {
            return;
        }
        List<Contract> old = List.copyOf(e.contracts);
        e.contracts.clear();
        e.rerollsToday = 0;
        data.setDirty();
        refresh(p);
        changed(p, old.stream().map(c -> c.id).toList());
        old.forEach(c -> giveBack(p, c));
    }

    private static void giveBack(ServerPlayer p, Contract c) {
        if (c.type == ContractType.DELIVERY && !c.completed && c.progress > 0) {
            ItemDelivery.giveOrMail(p, stacks(c.target, c.progress), MailKind.SYSTEM, Texts.tr("contracts.returned"),
                    "contracts:staff");
        }
    }

    /** {@code n} objets neufs, en piles. */
    public static List<ItemStack> stacks(String item, long n) {
        List<ItemStack> out = new ArrayList<>();
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(item);
        ItemStack one = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
        while (n > 0 && !one.isEmpty()) {
            int size = (int) Math.min(n, one.getMaxStackSize());
            out.add(one.copyWithCount(size));
            n -= size;
        }
        return out;
    }

    // --- lecture ---------------------------------------------------------------------------------------------

    private static Contract find(ContractsData.Entry e, UUID id) {
        for (Contract c : e.contracts) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return null;
    }

    /** Lecture seule : ne tire rien, ne marque rien. */
    public ContractSummary summary(UUID player) {
        ContractsData.Entry e = data.players.get(player);
        if (e == null || !ContractsConfig.enabled()) {
            return new ContractSummary(0, 0, 0);
        }
        long daily = key(ContractPeriod.DAILY);
        long weekly = key(ContractPeriod.WEEKLY);
        int active = 0;
        int today = 0;
        for (Contract c : e.contracts) {
            boolean running = c.periodKey >= (c.period == ContractPeriod.DAILY ? daily : weekly);
            if (running && !c.completed) {
                active++;
            }
            if (running && c.completed && c.period == ContractPeriod.DAILY) {
                today++;
            }
        }
        return new ContractSummary(active, today, e.weeklyKey >= weekly ? e.completedWeek : 0);
    }

    /** Cibles d'exploration encore à atteindre, sans rien tirer. */
    public List<Contract> activeExploration(ServerPlayer p) {
        ContractsData.Entry e = current(p);
        if (e == null) {
            return List.of();
        }
        return e.contracts.stream().filter(c -> c.type == ContractType.EXPLORE && !c.completed).toList();
    }

    /** Contrats remplis depuis toujours. */
    public long completed(UUID player) {
        ContractsData.Entry e = data.players.get(player);
        return e == null ? 0 : e.completedTotal;
    }

    /** {@code points} : la difficulté, qui départage ; {@code since} : quand ce total a été atteint. */
    public record Score(UUID player, String name, long value, long points, long since) {}

    /** Contrats remplis, cette semaine ou depuis toujours ; à égalité, les plus difficiles, puis le premier arrivé. */
    public List<Score> scores(boolean week, int n) {
        long weekly = key(ContractPeriod.WEEKLY);
        List<Score> out = new ArrayList<>();
        data.players.forEach((id, e) -> {
            long value = week ? (e.weeklyKey >= weekly ? e.completedWeek : 0) : e.completedTotal;
            if (value > 0) {
                out.add(new Score(id, e.name, value, week ? e.weekPoints : e.totalPoints, e.lastDone));
            }
        });
        out.sort(Comparator.comparingLong(Score::value).thenComparingLong(Score::points).reversed()
                .thenComparingLong(Score::since).thenComparing(Score::name));
        return out.size() > n ? new ArrayList<>(out.subList(0, n)) : out;
    }

    /** Pour les essais : le joueur repart de zéro. */
    public void forgetForTest(UUID player) {
        data.players.remove(player);
        SEEN.remove(player);
        data.setDirty();
    }

    /** Pour les essais : un Contrat choisi, avec les récompenses du barème. */
    public Contract addForTest(ServerPlayer p, ContractDraft d, int slot) {
        ContractsData.Entry e = data.players.computeIfAbsent(p.getUUID(), k -> {
            ContractsData.Entry n = new ContractsData.Entry();
            n.dailyKey = key(ContractPeriod.DAILY);
            n.weeklyKey = key(ContractPeriod.WEEKLY);
            return n;
        });
        e.name = p.getGameProfile().getName();
        Contract c = new Contract(UUID.randomUUID(), OrdersCategory.ID, slot, d,
                d.period() == ContractPeriod.DAILY ? e.dailyKey : e.weeklyKey,
                rewards(OrdersCategory.ID, d, new Random(1)));
        e.contracts.add(c);
        data.setDirty();
        return c;
    }

    private static void changed(ServerPlayer p, Collection<UUID> ids) {
        LISTENERS.forEach(l -> l.accept(p, ids));
    }
}
