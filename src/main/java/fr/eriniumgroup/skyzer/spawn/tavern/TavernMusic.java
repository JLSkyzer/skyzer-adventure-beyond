package fr.eriniumgroup.skyzer.spawn.tavern;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.spawn.SpawnState;
import fr.eriniumgroup.skyzer.spawn.markers.Reperes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Musique d'ambiance de la Taverne des Éveillés : les morceaux s'enchaînent tant que le joueur est dans la salle et
 * s'arrêtent à la sortie. Piloté par le serveur avec les paquets de son vanilla ; réglable avec le curseur « Blocs
 * musicaux/Jukebox ».
 */
public final class TavernMusic {

    /** Un morceau et sa durée en ticks (arrondie au-dessus) : le suivant part quand elle est écoulée. */
    public record Track(String name, int ticks) {}

    /** Ordre d'enchaînement. Tous en CC0, voir {@code assets/skyzer_beyond/sounds/music/CREDITS.txt}. */
    public static final List<Track> TRACKS = List.of(
            new Track("old_tower_inn", 1000),
            new Track("bards_tale", 1155),
            new Track("minstrel_dance", 1127),
            new Track("kings_feast", 1615),
            new Track("market_day", 1299),
            new Track("rejoicing", 837),
            new Track("crowded_pub", 681));

    private static final List<RegistryObject<SoundEvent>> SOUNDS = new ArrayList<>();

    static {
        for (Track t : TRACKS) {
            String id = "music.taverne." + t.name();
            SOUNDS.add(ModRegistries.SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(SkyzerBeyond.id(id))));
        }
    }

    private static final int CHECK_EVERY = 10;
    private static final Map<UUID, Playing> PLAYING = new HashMap<>();
    private static BlockPos marker;

    private record Playing(int track, int endsAt) {}

    private TavernMusic() {}

    /** Charge la classe pendant la construction du mod, pour que les sons soient enregistrés. */
    public static void init() {}

    /**
     * @param rel position relative au repère {@code musique_taverne}.
     * @return vrai dans la salle (19 x 15, du sol au faîte).
     */
    public static boolean inRoom(BlockPos rel) {
        return rel.getX() >= -12 && rel.getX() <= 6 && rel.getZ() >= -13 && rel.getZ() <= 1
                && rel.getY() >= -1 && rel.getY() <= 11;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % CHECK_EVERY != 0) {
            return;
        }
        Playing now = PLAYING.get(p.getUUID());
        if (!TavernConfig.MUSIC.get() || !insideTavern(p)) {
            if (now != null) {
                PLAYING.remove(p.getUUID());
                p.connection.send(new ClientboundStopSoundPacket(SOUNDS.get(now.track()).getId(), SoundSource.RECORDS));
            }
            return;
        }
        // la musique de fond de Minecraft se tait dans la salle
        p.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
        int time = p.server.getTickCount();
        if (now == null || time >= now.endsAt()) {
            int next = now == null ? p.getRandom().nextInt(TRACKS.size()) : (now.track() + 1) % TRACKS.size();
            play(p, next);
            PLAYING.put(p.getUUID(), new Playing(next, time + TRACKS.get(next).ticks()));
        }
    }

    private static void play(ServerPlayer p, int track) {
        Holder<SoundEvent> sound = SOUNDS.get(track).getHolder().orElseThrow();
        p.connection.send(new ClientboundSoundEntityPacket(sound, SoundSource.RECORDS, p, 0.6f, 1f, p.getRandom().nextLong()));
    }

    private static boolean insideTavern(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD) {
            return false;
        }
        SpawnState state = SpawnState.get(p.server);
        if (state.phase() != SpawnState.Phase.PLACED) {
            return false;
        }
        if (marker == null) {
            marker = Reperes.bundled().stream().filter(r -> r.bloc().equals("musique_taverne"))
                    .map(Reperes.Repere::pos).findFirst().orElse(BlockPos.ZERO);
        }
        return inRoom(p.blockPosition().subtract(state.anchor().offset(marker)));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        PLAYING.remove(e.getEntity().getUUID());
    }

    /** À la mort ou au changement de dimension, le client coupe ses sons : on repart de zéro. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        PLAYING.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        PLAYING.remove(e.getEntity().getUUID());
    }
}
