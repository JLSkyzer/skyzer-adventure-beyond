package fr.eriniumgroup.skyzer.space.city.event;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterRewards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.List;

/** Résonance : un quartier s'illumine, son défi repasse une fois sans délai, avec un bonus. */
public final class ResonanceEvent extends CityEvent {

    public static final String ID = "skyzer_beyond:resonance";
    public static final ResonanceEvent INSTANCE = new ResonanceEvent();
    private static final Quarter[] CHOICES = {Quarter.MARKET, Quarter.WORKSHOP, Quarter.OBSERVATORY, Quarter.GARDENS};

    @Nullable
    private Quarter quarter;
    private String current = "";

    private ResonanceEvent() {}

    /** Identifiant de la Résonance en cours sur ce quartier, ou {@code null}. */
    @Nullable
    public static String currentFor(Quarter q) {
        return INSTANCE.active() && INSTANCE.quarter == q ? INSTANCE.current : null;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    protected boolean enabled() {
        return CityConfig.RESONANCE_ENABLED.get();
    }

    @Override
    protected long minInterval() {
        return CityConfig.RESONANCE_MIN_INTERVAL.get();
    }

    @Override
    protected long maxInterval() {
        return CityConfig.RESONANCE_MAX_INTERVAL.get();
    }

    @Override
    protected int warning() {
        return 200;
    }

    @Override
    protected int duration() {
        return CityConfig.RESONANCE_DURATION.get();
    }

    @Override
    protected void began(ServerLevel city, List<ServerPlayer> players) {
        quarter = CHOICES[city.random.nextInt(CHOICES.length)];
        current = "res_" + city.getServer().overworld().getGameTime();
        QuarterRewards.light(city, quarter);
        city.getServer().getPlayerList().broadcastSystemMessage(
                Texts.tr("city.resonance.quarter", Texts.tr("city.quarter." + quarter.id())), false);
    }

    @Override
    protected void running(ServerLevel city, List<ServerPlayer> players) {
        if (quarter == null || ticks % 10 != 0) {
            return;
        }
        BlockPos center = new BlockPos(quarter.anchor().x(), 108, quarter.anchor().z());
        if (city.hasChunk(center.getX() >> 4, center.getZ() >> 4)) {
            city.sendParticles(ParticleTypes.END_ROD, center.getX(), center.getY(), center.getZ(), 30, 12, 6, 12, 0.02);
        }
    }

    @Override
    protected void ended(MinecraftServer server) {
        quarter = null;
        current = "";
    }

    @Override
    void reset() {
        super.reset();
        quarter = null;
        current = "";
    }
}
