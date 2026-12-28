package fr.eriniumgroup.skyzer.space.city.quarter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.space.city.City;
import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.mob.EliteSentinel;
import fr.eriniumgroup.skyzer.space.city.mob.FrostWarden;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.Riddle;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.world.guardian.FightSettings;
import fr.eriniumgroup.skyzer.world.guardian.GuardianFight;
import fr.eriniumgroup.skyzer.world.guardian.ScalingRule;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Défis en cours : au plus un par joueur, en mémoire. Un arrêt du serveur, une déconnexion ou une sortie de l'arène
 * les annulent : rien n'est donné, rien n'est perdu, le défi se refait.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class Challenges {

    public static final String SCREEN = "city_riddle";
    private static final double ARENA_LEASH = 32;
    private static final long FAIL_LOCK_MS = 5 * 60_000L;

    private static final class Riddling {
        Riddle riddle;
        Quarter quarter;
        int attempts;
    }

    private static final class Waves {
        BlockPos center;
        ServerLevel level;
        int wave;
        final List<EliteSentinel> alive = new ArrayList<>();
    }

    private static final class Garden {
        ServerLevel level;
        BlockPos center;
        FrostWarden warden;
        GuardianFight fight;
        int emptyTicks;
    }

    private static final Map<UUID, Riddling> RIDDLES = new HashMap<>();
    private static final Map<UUID, Waves> WAVES = new HashMap<>();
    /** Une Gardienne par autel de jardin. */
    private static final Map<BlockPos, Garden> GARDENS = new HashMap<>();

    private Challenges() {}

    /** Clic sur le phare d'un quartier (le Palais passe par l'autel). */
    public static boolean start(ServerPlayer p, Quarter q, BlockPos beacon) {
        if (!City.active() || !Guard.realPlayer(p) || p.isSpectator() || !Guard.near(p, beacon, 6.0)
                || q == Quarter.PALACE) {
            return false;
        }
        QuarterProgress.Entry e = QuarterProgress.get(p.server).peek(p.getUUID());
        if (!QuarterRewards.available(p, q)) {
            long now = System.currentTimeMillis();
            long left = Math.max(QuarterRules.minutesLeft(now, e.lastSuccess(q), QuarterRewards.cooldownMs()),
                    (e.lockedUntil(q) - now + 59_999) / 60_000);
            p.sendSystemMessage(Texts.tr("city.quarter.cooldown", left));
            return false;
        }
        return switch (q) {
            case MARKET, OBSERVATORY -> startRiddle(p, q, beacon);
            case WORKSHOP -> startWaves(p, beacon);
            case GARDENS -> startGarden(p, beacon);
            case PALACE -> false;
        };
    }

    public static boolean busy(UUID player) {
        return WAVES.containsKey(player);
    }

    // ------------------------------------------------------------------ énigmes

    private static boolean startRiddle(ServerPlayer p, Quarter q, BlockPos beacon) {
        Riddling r = RIDDLES.get(p.getUUID());
        // la même énigme et le même compte d'essais tant que la session dure : fermer l'écran ne les remet pas à neuf
        if (r == null || r.quarter != q) {
            Riddle drawn = CityFiles.draw(q, p.getRandom()).orElse(null);
            if (drawn == null) {
                p.sendSystemMessage(Texts.tr("city.riddle.none"));
                return false;
            }
            r = new Riddling();
            r.riddle = drawn;
            r.quarter = q;
            r.attempts = CityConfig.RIDDLE_ATTEMPTS.get();
            RIDDLES.put(p.getUUID(), r);
        }
        WebNet.open(p, SCREEN, view(p, r), beacon);
        return true;
    }

    private static JsonObject view(ServerPlayer p, Riddling r) {
        String locale = p.getLanguage();
        JsonObject o = new JsonObject();
        o.addProperty("quarterId", r.quarter.id());
        o.add("quarter", WebJson.text(Texts.tr("city.quarter." + r.quarter.id())));
        o.addProperty("question", Riddle.text(r.riddle.question(), locale));
        o.addProperty("kind", r.riddle.isSequence() ? "sequence" : "text");
        JsonArray choices = new JsonArray();
        r.riddle.choices().forEach(c -> choices.add(Riddle.text(c, locale)));
        o.add("choices", choices);
        o.addProperty("length", r.riddle.sequence().size());
        o.addProperty("attemptsLeft", r.attempts);
        return o;
    }

    /** Réponse de l'écran : tout est revérifié ici. */
    public static void answer(ServerPlayer p, JsonObject payload) {
        Riddling r = RIDDLES.get(p.getUUID());
        if (r == null || !City.active() || !Guard.realPlayer(p)
                || !WebSessions.current(p).map(SCREEN::equals).orElse(false)) {
            return;
        }
        BlockPos beacon = WebSessions.pos(p).orElse(null);
        if (beacon == null || !Guard.near(p, beacon, 8.0)) {
            return;
        }
        boolean right;
        try {
            if (r.riddle.isSequence()) {
                JsonArray a = payload.getAsJsonArray("sequence");
                if (a == null || a.size() != r.riddle.sequence().size()) {
                    return;
                }
                List<Integer> seq = new ArrayList<>();
                a.forEach(i -> seq.add(i.getAsInt()));
                right = r.riddle.check(seq);
            } else {
                String text = payload.get("text").getAsString();
                if (!Guard.shortString(text, Riddle.MAX_ANSWER)) {
                    return;
                }
                right = r.riddle.check(text);
            }
        } catch (RuntimeException e) {
            return; // charge utile mal formée : ne compte pas comme un essai
        }
        if (right) {
            RIDDLES.remove(p.getUUID());
            WebNet.close(p, SCREEN);
            QuarterRewards.succeed(p, r.quarter);
        } else if (--r.attempts <= 0) {
            RIDDLES.remove(p.getUUID());
            QuarterProgress.get(p.server).lock(p.getUUID(), r.quarter, System.currentTimeMillis() + FAIL_LOCK_MS);
            WebNet.close(p, SCREEN);
            p.sendSystemMessage(Texts.tr("city.riddle.failed"));
        } else {
            WebNet.push(p, SCREEN, view(p, r));
        }
    }

    // ------------------------------------------------------------------ vagues de l'Atelier

    private static boolean startWaves(ServerPlayer p, BlockPos beacon) {
        if (WAVES.containsKey(p.getUUID())) {
            p.sendSystemMessage(Texts.tr("city.waves.running"));
            return false;
        }
        Waves w = new Waves();
        w.level = p.serverLevel();
        w.center = beacon.immutable();
        WAVES.put(p.getUUID(), w);
        nextWave(p, w);
        return true;
    }

    private static int[] waveSizes() {
        return QuarterRules.waves(CityConfig.WAVE_FIRST.get(), CityConfig.WAVE_STEP.get(), CityConfig.WAVE_COUNT.get());
    }

    private static void nextWave(ServerPlayer p, Waves w) {
        int size = waveSizes()[w.wave++];
        List<BlockPos> spots = w.level.dimension() == SkyzerDimensions.FROZEN_CITY
                ? CityState.get(p.server).points(Quarter.WORKSHOP, "wave") : List.of();
        for (int i = 0; i < size; i++) {
            EliteSentinel s = CityContent.ELITE_SENTINEL.get().create(w.level);
            if (s == null) {
                continue;
            }
            BlockPos at;
            if (spots.isEmpty()) {
                double a = i * Math.PI * 2 / size;
                at = w.center.offset((int) Math.round(Math.cos(a) * 3), 0, (int) Math.round(Math.sin(a) * 3));
            } else {
                at = spots.get((i + w.wave * 3) % spots.size());
            }
            s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            s.setChallenger(p.getUUID());
            s.finalizeSpawn(w.level, w.level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            s.setHome(w.center);
            w.level.addFreshEntity(s);
            w.alive.add(s);
        }
        p.sendSystemMessage(Texts.tr("city.waves.wave", w.wave, waveSizes().length));
    }

    /** Faux : le défi est terminé (réussi ou échoué). */
    private static boolean stepWaves(ServerPlayer p, Waves w) {
        if (!p.isAlive() || p.level() != w.level || p.isSpectator()
                || p.distanceToSqr(w.center.getX() + 0.5, w.center.getY(), w.center.getZ() + 0.5) > ARENA_LEASH * ARENA_LEASH) {
            p.sendSystemMessage(Texts.tr("city.waves.failed"));
            return false;
        }
        // tuées seulement : une Sentinelle déchargée ou retirée autrement fait échouer le défi, sans récompense
        for (Iterator<EliteSentinel> it = w.alive.iterator(); it.hasNext(); ) {
            EliteSentinel s = it.next();
            if (s.isDeadOrDying()) {
                it.remove();
            } else if (s.isRemoved()) {
                p.sendSystemMessage(Texts.tr("city.waves.failed"));
                return false;
            }
        }
        if (!w.alive.isEmpty()) {
            return true;
        }
        if (w.wave < waveSizes().length) {
            nextWave(p, w);
            return true;
        }
        QuarterRewards.succeed(p, Quarter.WORKSHOP);
        return false;
    }

    private static void clear(Waves w) {
        w.alive.stream().filter(s -> !s.isDeadOrDying()).forEach(Entity::discard);
        w.alive.clear();
    }

    // ------------------------------------------------------------------ Gardienne des Jardins

    private static boolean startGarden(ServerPlayer p, BlockPos beacon) {
        Garden g = GARDENS.get(beacon);
        if (g != null) {
            p.sendSystemMessage(Texts.tr("city.garden.join"));
            return true;
        }
        ServerLevel level = p.serverLevel();
        FrostWarden warden = CityContent.FROST_WARDEN.get().create(level);
        if (warden == null) {
            return false;
        }
        BlockPos at = level.dimension() == SkyzerDimensions.FROZEN_CITY
                ? CityState.get(p.server).points(Quarter.GARDENS, "warden").stream().findFirst().orElse(beacon.north(5))
                : beacon.north(3);
        warden.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        warden.bindArena(beacon);
        level.addFreshEntity(warden);
        g = new Garden();
        g.level = level;
        g.center = beacon.immutable();
        g.warden = warden;
        Component title = warden.getType().getDescription();
        g.fight = new GuardianFight(warden, new FightSettings(title, BossEvent.BossBarColor.BLUE, 28.0,
                new ScalingRule(0.6, 0.15, 8), 0.02,
                // rien pour qui aide un ami pendant son attente du quartier
                id -> QuarterRewards.available(level.getServer(), id, Quarter.GARDENS) ? SkyzerBeyond.id("entities/frost_warden") : null,
                (pl, r) -> List.of()));
        g.fight.tick(level, g.center);
        GARDENS.put(g.center, g);
        return true;
    }

    private static boolean stepGarden(MinecraftServer server, Garden g) {
        if (g.warden.isDeadOrDying()) {
            for (UUID id : g.fight.finish(g.level)) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) {
                    QuarterRewards.succeed(p, Quarter.GARDENS);
                } else {
                    QuarterProgress.get(server).addPending(id, "quarter:" + Quarter.GARDENS.id());
                }
            }
            return false;
        }
        boolean someone = g.level.players().stream().anyMatch(p -> !p.isSpectator() && p.isAlive()
                && p.distanceToSqr(g.center.getCenter()) < 40 * 40);
        g.emptyTicks = someone ? 0 : g.emptyTicks + 20;
        if (g.warden.isRemoved() || g.emptyTicks >= 600) {
            g.fight.discard();
            g.warden.discard();
            return false;
        }
        g.fight.tick(g.level, g.center);
        return true;
    }

    // ------------------------------------------------------------------ vie des sessions

    /** Un pas de tous les défis (toutes les 20 ticks ; les tests l'appellent à la main). */
    public static void step(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Waves>> it = WAVES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Waves> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !stepWaves(p, e.getValue())) {
                clear(e.getValue());
                it.remove();
            }
        }
        GARDENS.values().removeIf(g -> !stepGarden(server, g));
    }

    public static void abandon(UUID player) {
        RIDDLES.remove(player);
        Waves w = WAVES.remove(player);
        if (w != null) {
            clear(w);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.getServer().getTickCount() % 20 == 0
                && (!WAVES.isEmpty() || !GARDENS.isEmpty())) {
            step(e.getServer());
        }
    }

    /** Gains dus à un joueur absent à la victoire : donnés à sa vraie entrée en jeu. */
    @SubscribeEvent
    public static void entered(fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent e) {
        ServerPlayer p = e.getPlayer();
        if (!City.active() || !Guard.realPlayer(p)) {
            return;
        }
        QuarterRewards.refresh(p);
        for (String what : QuarterProgress.get(p.server).takePending(p.getUUID())) {
            if (what.startsWith("quarter:")) {
                Quarter q = Quarter.byId(what.substring(8));
                if (q != null) {
                    QuarterRewards.succeed(p, q);
                }
            } else if (what.startsWith("chronicle:")) {
                QuarterRewards.completeQuest(p, what.substring(10));
            }
        }
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        abandon(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        RIDDLES.clear();
        WAVES.clear();
        GARDENS.clear();
    }
}
