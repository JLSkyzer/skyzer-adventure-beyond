package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.codex.web.CodexScreen;
import fr.eriniumgroup.skyzer.contracts.reward.CosmeticReward;
import fr.eriniumgroup.skyzer.contracts.reward.TitleReward;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.EclatsReward;
import fr.eriniumgroup.skyzer.economy.reward.ItemDelivery;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardContext;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import fr.eriniumgroup.skyzer.economy.reward.XpReward;
import fr.eriniumgroup.skyzer.mail.MailKind;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Lecture des fragments et récompenses de collection. Tout est décidé ici, sur le thread serveur. */
public final class CodexService {

    public enum ReadResult { NEW, ALREADY_READ, UNKNOWN }

    /** Attentes déjà signalées (joueur/collection) : la récompense est retentée souvent, annoncée une seule fois. */
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();

    private final MinecraftServer server;

    private CodexService(MinecraftServer server) {
        this.server = server;
    }

    public static CodexService get(MinecraftServer server) {
        return new CodexService(server);
    }

    private CodexData data() {
        return CodexData.get(server);
    }

    static String key(String collection, int index) {
        return collection + "#" + index;
    }

    /** Rien n'est inscrit pour un fragment forgé, un faux joueur, un mort ou un Codex désactivé. */
    public ReadResult read(ServerPlayer p, ItemStack fragment) {
        if (!CodexConfig.enabled() || !Guard.realPlayer(p) || !p.isAlive()) {
            return ReadResult.UNKNOWN;
        }
        CodexFragmentItem.Ref ref = CodexFragmentItem.ref(fragment).orElse(null);
        CodexCollection c = ref == null ? null : CodexCollections.get(ref.collection()).orElse(null);
        if (c == null || ref.index() < 0 || ref.index() >= c.fragments().size()) {
            p.sendSystemMessage(Texts.tr("codex.unknown_fragment"));
            return ReadResult.UNKNOWN;
        }
        String key = key(c.id(), ref.index());
        ItemStack icon = fragment.copyWithCount(1);
        boolean added = data().edit(p.getUUID()).read.add(key);
        if (added) {
            data().setDirty();
            CodexNetwork.toast(p, CodexText.of(c.fragments().get(ref.index()).title()), icon);
            QuestEvents.fire(p, QuestEvent.CODEX_READ);
        }
        // aussi à la relecture : une récompense restée en attente est retentée
        checkCollection(p, c.id());
        // après la récompense : un objet livré dans la case libérée serait détruit par le jeu au retour de use()
        if (added && CodexConfig.get(CodexConfig.CONSUME_ON_READ, true)) {
            fragment.shrink(1);
        }
        CodexScreen.show(p, key);
        return added ? ReadResult.NEW : ReadResult.ALREADY_READ;
    }

    public Set<String> readOf(UUID player) {
        return data().read(player);
    }

    public Set<String> rewardedOf(UUID player) {
        return data().rewarded(player);
    }

    public int readCount(UUID player, CodexCollection c) {
        Set<String> read = readOf(player);
        int n = 0;
        for (int i = 0; i < c.fragments().size(); i++) {
            if (read.contains(key(c.id(), i))) {
                n++;
            }
        }
        return n;
    }

    public boolean isComplete(UUID player, String collection) {
        CodexCollection c = CodexCollections.get(collection).orElse(null);
        return c != null && readCount(player, c) == c.fragments().size();
    }

    /**
     * Donne la récompense d'une collection complète, une seule fois : marquée puis remise dans le même appel. Si l'une
     * des récompenses ne peut pas être donnée (titre pas encore défini…), rien n'est marqué : elle sera retentée.
     * L'attente est journalisée et annoncée une fois par joueur et collection, jusqu'à l'arrêt du serveur.
     */
    public boolean checkCollection(ServerPlayer p, String collection) {
        if (!CodexConfig.enabled() || !Guard.realPlayer(p) || !p.isAlive() || !isComplete(p.getUUID(), collection)
                || data().rewarded(p.getUUID()).contains(collection)) {
            return false;
        }
        CodexCollection c = CodexCollections.get(collection).orElseThrow();
        List<Reward> rewards = rewardsOf(c);
        for (Reward r : rewards) {
            if (!r.available(server)) {
                if (PENDING.add(p.getUUID() + "/" + collection)) {
                    SkyzerBeyond.LOGGER.error("[Codex] {}: reward '{}' unavailable, {} will receive it later",
                            collection, r.type(), p.getGameProfile().getName());
                    p.sendSystemMessage(Texts.tr("codex.reward.pending"));
                }
                return false;
            }
        }
        data().edit(p.getUUID()).rewarded.add(collection);
        data().setDirty();
        RewardGranter.grant(p, rewards, "codex:" + collection);
        p.sendSystemMessage(Texts.tr("codex.collection.complete", CodexText.of(c.title())));
        return true;
    }

    static void forgetPending() {
        PENDING.clear();
    }

    private static List<Reward> rewardsOf(CodexCollection c) {
        List<Reward> out = new ArrayList<>();
        ItemStack result = c.planResult();
        out.add(new StackReward(result.isEmpty() ? ItemStack.EMPTY : CodexItems.plan(result)));
        if (c.eclats() > 0) {
            out.add(new EclatsReward(c.eclats()));
        }
        if (c.xp() > 0) {
            out.add(new XpReward(c.xp(), 0));
        }
        c.titleReward().ifPresent(t -> out.add(new TitleReward(t)));
        c.cosmeticReward().ifPresent(x -> out.add(new CosmeticReward(x)));
        out.addAll(c.extraRewards());
        return out;
    }

    /** Un fragment non lu de ce joueur au hasard, sinon n'importe lequel. */
    public int pickIndex(UUID player, CodexCollection c, RandomSource random) {
        Set<String> read = readOf(player);
        List<Integer> unread = new ArrayList<>();
        for (int i = 0; i < c.fragments().size(); i++) {
            if (!read.contains(key(c.id(), i))) {
                unread.add(i);
            }
        }
        return unread.isEmpty() ? random.nextInt(c.fragments().size()) : unread.get(random.nextInt(unread.size()));
    }

    /** Nombre de Fragments déjà lus qu'il faut rendre pour en recevoir un qui manque. */
    public static final int TRADE = 3;

    /** Un Fragment du sac que ce joueur a déjà lu, et qui peut servir pour {@code target}. */
    private static boolean spare(ItemStack stack, Set<String> read, CodexCollection target) {
        CodexFragmentItem.Ref ref = CodexFragmentItem.ref(stack).orElse(null);
        return ref != null && read.contains(key(ref.collection(), ref.index()))
                && (!target.ownDoublesOnly() || ref.collection().equals(target.id()));
    }

    /** Doubles du sac utilisables pour une collection. */
    public int doubles(ServerPlayer p, CodexCollection target) {
        Set<String> read = readOf(p.getUUID());
        int n = 0;
        for (ItemStack stack : p.getInventory().items) {
            if (spare(stack, read, target)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    /** Trois doubles contre un Fragment qui manque, de préférence un que le joueur n'a pas déjà dans son sac. */
    public boolean trade(ServerPlayer p, String collection) {
        CodexCollection c = CodexCollections.get(collection).orElse(null);
        if (!CodexConfig.enabled() || !Guard.realPlayer(p) || !p.isAlive() || c == null || isComplete(p.getUUID(), collection)
                || doubles(p, c) < TRADE) {
            return false;
        }
        Set<String> read = readOf(p.getUUID());
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < c.fragments().size(); i++) {
            if (!read.contains(key(c.id(), i))) {
                missing.add(i);
            }
        }
        List<Integer> fresh = new ArrayList<>(missing);
        for (ItemStack stack : p.getInventory().items) {
            CodexFragmentItem.ref(stack).filter(r -> r.collection().equals(c.id())).ifPresent(r -> fresh.remove((Integer) r.index()));
        }
        List<Integer> pool = fresh.isEmpty() ? missing : fresh;
        int index = pool.get(p.getRandom().nextInt(pool.size()));
        int left = TRADE;
        for (ItemStack stack : p.getInventory().items) {
            if (left > 0 && spare(stack, read, c)) {
                int n = Math.min(left, stack.getCount());
                stack.shrink(n);
                left -= n;
            }
        }
        ItemDelivery.giveOrMail(p, List.of(CodexItems.fragment(c.id(), index)), MailKind.SYSTEM, CodexText.of(c.title()), "codex:trade");
        return true;
    }

    /** Staff : oublie les lectures et la récompense (d'une collection, ou de toutes). */
    public void reset(UUID player, @Nullable String collection) {
        CodexData.Entry e = data().edit(player);
        if (collection == null) {
            e.read.clear();
            e.rewarded.clear();
        } else {
            e.read.removeIf(k -> k.startsWith(collection + "#"));
            e.rewarded.remove(collection);
        }
        data().setDirty();
    }

    /** Une pile exacte (le plan et ses données), livrée avec les autres objets. Jamais écrite en JSON. */
    private record StackReward(ItemStack stack) implements Reward {

        @Override
        public String type() {
            return "codex_plan";
        }

        @Override
        public void apply(ServerPlayer player, RewardContext ctx) {
            ctx.giveItem(stack.copy());
        }

        @Override
        public boolean available(MinecraftServer server) {
            return !stack.isEmpty();
        }

        @Override
        public Component describe(Locale locale) {
            return stack.getHoverName();
        }

        @Override
        public ItemStack icon() {
            return stack;
        }
    }
}
