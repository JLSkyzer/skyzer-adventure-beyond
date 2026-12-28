package fr.eriniumgroup.skyzer.space.city.event;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.CityNetwork;
import fr.eriniumgroup.skyzer.space.equipment.ThermalProtection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

import java.util.List;

/** Tempête de givre : froid selon la combinaison, brume, butin bonus et Échos. */
public final class FrostStormEvent extends CityEvent {

    public static final String ID = "skyzer_beyond:frost_storm";
    public static final FrostStormEvent INSTANCE = new FrostStormEvent();

    private FrostStormEvent() {}

    @Override
    public String id() {
        return ID;
    }

    @Override
    protected boolean enabled() {
        return CityConfig.FROST_STORM_ENABLED.get();
    }

    @Override
    protected long minInterval() {
        return CityConfig.FROST_STORM_MIN_INTERVAL.get();
    }

    @Override
    protected long maxInterval() {
        return CityConfig.FROST_STORM_MAX_INTERVAL.get();
    }

    @Override
    protected int warning() {
        return CityConfig.FROST_STORM_WARNING.get();
    }

    @Override
    protected int duration() {
        return CityConfig.FROST_STORM_DURATION.get();
    }

    @Override
    protected void running(ServerLevel city, List<ServerPlayer> players) {
        if (ticks % CityConfig.FROST_STORM_EFFECT_INTERVAL.get() == 0) {
            players.forEach(FrostStormEvent::chill);
        }
        if (ticks % 100 == 0) {
            // renvoyé régulièrement : un joueur qui arrive pendant la tempête voit la brume
            players.forEach(p -> CityNetwork.storm(p, true, CityConfig.FROST_STORM_FOG.get()));
        }
        if (ticks % 200 == 0) {
            players.forEach(p -> StormEchoSpawner.spawn(city, p));
        }
    }

    /** Un toit au-dessus de la tête, à n'importe quelle hauteur. */
    static boolean sheltered(ServerPlayer p) {
        return p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()) > p.getEyeY() + 0.5;
    }

    /** Rien sous un toit. Dehors, selon la protection : sans doublure le froid blesse, avec il ralentit, complète rien. */
    public static void chill(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || sheltered(p)) {
            return;
        }
        int level = ThermalProtection.coldLevel(p);
        if (level == 1) {
            p.hurt(p.damageSources().freeze(), CityConfig.FROST_STORM_DAMAGE.get().floatValue());
        }
        if (level == 1 || level == 2) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        }
    }

    @Override
    protected void ended(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(p -> CityNetwork.storm(p, false, 0));
        ServerLevel city = server.getLevel(dimension());
        if (city != null) {
            StormEchoSpawner.dissipate(city);
        }
    }

    /** Créature hostile abattue par un joueur pendant la tempête : butin bonus. */
    public void bonus(LivingDropsEvent e) {
        LivingEntity mob = e.getEntity();
        if (!active() || !(mob.level() instanceof ServerLevel level) || level.dimension() != dimension()
                || !(mob instanceof Enemy) || !(e.getSource().getEntity() instanceof ServerPlayer p)
                || p instanceof net.minecraftforge.common.util.FakePlayer) {
            return;
        }
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mob)
                .withParameter(LootContextParams.ORIGIN, mob.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, e.getSource())
                .withParameter(LootContextParams.KILLER_ENTITY, p)
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, p)
                .create(LootContextParamSets.ENTITY);
        level.getServer().getLootData().getLootTable(SkyzerBeyond.id("gameplay/frost_storm_bonus"))
                .getRandomItems(params)
                .forEach(stack -> e.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY(), mob.getZ(), stack)));
    }
}
