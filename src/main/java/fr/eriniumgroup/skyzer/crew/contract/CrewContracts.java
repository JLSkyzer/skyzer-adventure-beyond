package fr.eriniumgroup.skyzer.crew.contract;

import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.category.OrdersCategory;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.draw.ContractDrawer;
import fr.eriniumgroup.skyzer.contracts.draw.DrawRequest;
import fr.eriniumgroup.skyzer.contracts.draw.RewardScale;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.contracts.reward.ContractPay;
import fr.eriniumgroup.skyzer.contracts.reward.ReputationReward;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.progress.ActProvider;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewConfig;
import fr.eriniumgroup.skyzer.crew.CrewMember;
import fr.eriniumgroup.skyzer.crew.CrewResult;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.economy.reward.EclatsReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Le Contrat commun de la semaine. Un seul tirage par semaine et par Équipage ; il paie une fois, à la Caisse, et la
 * réputation va à ceux qui ont vraiment participé.
 */
public final class CrewContracts {

    private final MinecraftServer server;
    private final CrewContractData data;

    private CrewContracts(MinecraftServer server) {
        this.server = server;
        this.data = SkyzerData.get(server, "crew_contracts", CrewContractData::load, CrewContractData::new);
    }

    public static CrewContracts get(MinecraftServer server) {
        return new CrewContracts(server);
    }

    private static long week() {
        return ContractsConfig.clock().periodKey(ContractPeriod.WEEKLY, Instant.ofEpochMilli(CrewService.now()));
    }

    private static boolean enabled() {
        return CrewConfig.contractEnabled() && ContractsConfig.enabled();
    }

    /** Membres vus depuis {@code activeDays} jours, au moins un. */
    public int activeMembers(Crew crew) {
        PlayerRecords records = PlayerRecords.get(server);
        long limit = CrewService.now() - CrewConfig.contractActiveMillis();
        int n = 0;
        for (CrewMember m : crew.members()) {
            if (server.getPlayerList().getPlayer(m.id()) != null
                    || records.byId(m.id()).map(r -> r.lastSeen() >= limit).orElse(false)) {
                n++;
            }
        }
        return Math.max(1, n);
    }

    /** Le Contrat de la semaine ; le tire s'il manque. */
    @Nullable
    public Contract current(Crew crew) {
        if (!enabled()) {
            return null;
        }
        CrewContractData.Entry e = data.crews.computeIfAbsent(crew.id(), k -> new CrewContractData.Entry());
        long week = week();
        if (e.contract != null && e.week >= week) {
            return e.contract;
        }
        Contract drawn = draw(crew, week, e.contract == null ? Set.of() : Set.of(e.contract.target));
        if (drawn == null) {
            // rien à tirer (cibles pas encore prêtes) : l'ancien reste, nouvel essai à la prochaine lecture
            return e.week >= week ? e.contract : null;
        }
        start(e, drawn, week);
        return drawn;
    }

    private void start(CrewContractData.Entry e, Contract c, long week) {
        e.contract = c;
        e.week = week;
        e.parts.clear();
        data.setDirty();
    }

    @Nullable
    private Contract draw(Crew crew, long week, Set<String> exclude) {
        ContractPools pools = ContractPoolCache.pools();
        if (pools == ContractPools.EMPTY) {
            return null;
        }
        ContractsFiles.Loaded files = ContractsFiles.get();
        Random random = new Random();
        int act = ActProvider.currentAct(server, crew.captain().id());
        SkyzerOrder[] orders = SkyzerOrder.values();
        for (int i = 0; i < orders.length; i++) {
            SkyzerOrder order = orders[(int) Math.floorMod(week + crew.id().hashCode() + i, (long) orders.length)];
            // une exploration ne se partage pas : une seule visite la remplirait
            Map<ContractType, Integer> weights = new EnumMap<>(ContractType.class);
            weights.putAll(files.rewards().typeWeights(order));
            weights.put(ContractType.EXPLORE, 0);
            Optional<ContractDraft> d = ContractDrawer.draw(pools, files.difficulty(),
                    new DrawRequest(order, ContractPeriod.WEEKLY, act, exclude, 0, weights), random);
            if (d.isPresent() && d.get().type() != ContractType.EXPLORE) {
                return scaled(crew, d.get(), week);
            }
        }
        return null;
    }

    private Contract scaled(Crew crew, ContractDraft d, long week) {
        double factor = CrewContractMath.factor(activeMembers(crew), CrewConfig.contractPerMember());
        ContractDraft big = d.withRequired(CrewContractMath.scale(d.required(), factor));
        RewardScale.Entry scale = ContractsFiles.get().rewards().lookup(OrdersCategory.ID, d.order(), d.type(), d.difficulty(), d.period());
        List<Reward> rewards = new ArrayList<>();
        if (scale.eclats() > 0) {
            rewards.add(new EclatsReward(ContractPay.eclats(server, ContractsFiles.get().rewards(), big,
                    CrewContractMath.scale(scale.eclats(), factor))));
        }
        if (scale.reputation() > 0) {
            rewards.add(new ReputationReward(d.order().id(), scale.reputation()));
        }
        return new Contract(UUID.randomUUID(), "crew", 0, big, week, rewards);
    }

    /** Appelé pour chaque avancée de Contrat d'un vrai joueur vivant. */
    public static void onProgress(ServerPlayer p, ContractType type, TargetKind kind, String target, long delta) {
        if (!enabled()) {
            return;
        }
        Crew crew = CrewService.get(p.server).of(p.getUUID()).orElse(null);
        if (crew == null) {
            return;
        }
        CrewContracts service = get(p.server);
        Contract c = service.current(crew);
        if (c != null && !c.completed && c.type == type && c.type != ContractType.DELIVERY && c.kind == kind && c.target.equals(target)) {
            service.add(crew, c, p.getUUID(), delta);
        }
    }

    /** Livre ce que le joueur a sur lui ; rend le nombre d'objets pris. */
    public int deliver(ServerPlayer p) {
        Crew crew = CrewService.get(server).of(p.getUUID()).orElse(null);
        Contract c = crew == null || !p.isAlive() || p.isSpectator() ? null : current(crew);
        if (c == null || c.completed || c.type != ContractType.DELIVERY) {
            return 0;
        }
        int taken = (int) ContractService.takeDeliverable(p, c.target, c.required - c.progress);
        if (taken > 0) {
            add(crew, c, p.getUUID(), taken);
        }
        return taken;
    }

    /** Vrai si le Contrat de la semaine peut encore être échangé : rien d'apporté, et pas déjà changé. */
    public boolean changeable(Crew crew) {
        Contract c = current(crew);
        CrewContractData.Entry e = data.crews.get(crew.id());
        return c != null && !c.completed && c.progress == 0 && e.changedWeek < week() && CrewConfig.contractChangeCents() >= 0;
    }

    /** Un autre Contrat à la place, une fois par semaine, payé par la Caisse. */
    public CrewResult change(ServerPlayer p) {
        CrewService crews = CrewService.get(server);
        Crew crew = CrewConfig.enabled() ? crews.of(p.getUUID()).orElse(null) : null;
        if (crew == null) {
            return CrewResult.fail("no_crew");
        }
        if (!crew.can(p.getUUID(), CrewRight.MANAGE)) {
            return CrewResult.fail("no_right");
        }
        if (!changeable(crew)) {
            return CrewResult.fail("contract_locked");
        }
        CrewContractData.Entry e = data.crews.get(crew.id());
        // le tirage d'abord : on ne fait pas payer un échange impossible
        Contract drawn = draw(crew, e.week, Set.of(e.contract.target));
        if (drawn == null) {
            return CrewResult.fail("contract_no_other");
        }
        String name = p.getGameProfile().getName();
        if (!crews.spend(crew, CrewConfig.contractChangeCents(), TxType.FEE, "contract_change", name)) {
            return CrewResult.fail("vault_poor");
        }
        e.changedWeek = week();
        start(e, drawn, e.week);
        crews.announce(crew, Texts.tr("crew.notice.contract_changed", name));
        return CrewResult.ok("contract_changed");
    }

    /** Staff : un autre Contrat, gratuitement ; faux si rien d'autre ne peut être tiré. */
    public boolean replaceForStaff(Crew crew) {
        Contract old = current(crew);
        CrewContractData.Entry e = data.crews.get(crew.id());
        Contract drawn = old == null ? null : draw(crew, e.week, Set.of(old.target));
        if (drawn == null) {
            return false;
        }
        giveBack(crew, e);
        start(e, drawn, e.week);
        return true;
    }

    /** Staff : le même Contrat reprend à zéro ; ce qui a été livré retourne à chacun. */
    public boolean resetForStaff(Crew crew) {
        Contract c = current(crew);
        if (c == null) {
            return false;
        }
        CrewContractData.Entry e = data.crews.get(crew.id());
        giveBack(crew, e);
        c.progress = 0;
        c.completed = false;
        e.changedWeek = Long.MIN_VALUE;
        e.parts.clear();
        data.setDirty();
        return true;
    }

    private void giveBack(Crew crew, CrewContractData.Entry e) {
        if (e.contract == null || e.contract.completed || e.contract.type != ContractType.DELIVERY) {
            return;
        }
        String item = e.contract.target;
        e.parts.forEach((player, n) -> MailService.get(server).deliver(player, Mail.create(MailKind.SYSTEM, crew.name(),
                Texts.tr("contracts.returned"), "", ContractService.stacks(item, n), 0)));
    }

    private void add(Crew crew, Contract c, UUID player, long delta) {
        long added = Math.min(delta, c.required - c.progress);
        if (added <= 0) {
            return;
        }
        CrewContractData.Entry e = data.crews.get(crew.id());
        c.progress += added;
        e.parts.merge(player, added, Long::sum);
        data.setDirty();
        if (c.progress >= c.required) {
            complete(crew, e, c);
        }
    }

    private void complete(Crew crew, CrewContractData.Entry e, Contract c) {
        // marqué avant de payer : il ne paie jamais deux fois
        c.completed = true;
        e.completed++;
        data.setDirty();
        long minimum = CrewContractMath.minimum(c.required, CrewConfig.contractMinShare());
        CrewService crews = CrewService.get(server);
        for (Reward r : c.rewards) {
            if (r instanceof EclatsReward money) {
                crews.earn(crew, money.cents(), TxType.REWARD, "contract", crew.name());
            } else if (r instanceof ReputationReward reputation) {
                SkyzerOrder order = SkyzerOrder.byId(reputation.order()).orElse(c.order);
                e.parts.forEach((player, n) -> {
                    if (n >= minimum && crew.member(player).isPresent()) {
                        ReputationService.get(server).add(player, order, reputation.amount(), "crew:contract:" + c.id);
                    }
                });
            }
        }
        crews.announce(crew, Texts.tr("crew.notice.contract_done"));
    }

    public long part(Crew crew, UUID player) {
        CrewContractData.Entry e = data.crews.get(crew.id());
        return e == null ? 0 : e.parts.getOrDefault(player, 0L);
    }

    public int completed(UUID crew) {
        CrewContractData.Entry e = data.crews.get(crew);
        return e == null ? 0 : e.completed;
    }

    public void forget(UUID crew) {
        if (data.crews.remove(crew) != null) {
            data.setDirty();
        }
    }

    /** Pour les essais : impose le Contrat de la semaine, aux quantités de cet Équipage. */
    public Contract startForTest(Crew crew, ContractDraft d) {
        CrewContractData.Entry e = data.crews.computeIfAbsent(crew.id(), k -> new CrewContractData.Entry());
        Contract c = scaled(crew, d, week());
        start(e, c, week());
        return c;
    }
}
