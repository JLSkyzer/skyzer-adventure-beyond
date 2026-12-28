package fr.eriniumgroup.skyzer.space.city.boss;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.space.city.City;
import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.quarter.CityState;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterRules;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.world.guardian.FightSettings;
import fr.eriniumgroup.skyzer.world.guardian.GuardianFight;
import fr.eriniumgroup.skyzer.world.guardian.LootDelivery;
import fr.eriniumgroup.skyzer.world.guardian.ScalingRule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Prêt, combat, repos. Rien n'est sauvegardé : après un arrêt ou un déchargement l'autel est prêt et l'Écho (non
 * sauvegardé) a disparu, sans butin ni défaite.
 */
public class RuptureAltarBlockEntity extends BlockEntity {

    public enum State { READY, ACTIVE, COOLDOWN }

    private State state = State.READY;
    @Nullable
    private EchoOfRupture echo;
    @Nullable
    private GuardianFight fight;
    private long readyAt;
    private int emptyTicks;

    public RuptureAltarBlockEntity(BlockPos pos, BlockState blockState) {
        super(CityContent.ALTAR_ENTITY.get(), pos, blockState);
    }

    public State state() {
        return state;
    }

    @Nullable
    public EchoOfRupture echo() {
        return echo;
    }

    public boolean summon(ServerPlayer p) {
        if (!(level instanceof ServerLevel server) || !City.active() || !Guard.realPlayer(p) || p.isSpectator()
                || !Guard.near(p, worldPosition, 6.0)) {
            return false;
        }
        if (state != State.READY) {
            p.sendSystemMessage(Texts.tr(state == State.ACTIVE ? "city.boss.running" : "city.boss.resting"));
            return false;
        }
        if (!QuarterRules.bossUnlocked(QuarterProgress.get(p.server).peek(p.getUUID()).everDone,
                CityConfig.REQUIRE_QUARTERS.get())) {
            p.sendSystemMessage(Texts.tr("city.boss.locked"));
            return false;
        }
        EchoOfRupture boss = CityContent.ECHO_OF_RUPTURE.get().create(server);
        if (boss == null) {
            return false;
        }
        BlockPos at = server.dimension() == SkyzerDimensions.FROZEN_CITY
                ? CityState.get(p.server).points(Quarter.PALACE, "boss").stream().findFirst()
                .orElse(worldPosition.north(5))
                : worldPosition.north(3);
        boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        boss.bindArena(worldPosition);
        server.addFreshEntity(boss);
        echo = boss;
        fight = new GuardianFight(boss, new FightSettings(boss.getType().getDescription(),
                BossEvent.BossBarColor.PURPLE, EchoOfRupture.ARENA_RADIUS, new ScalingRule(0.7, 0.15, 12), 0.02,
                id -> FinalBoss.lootTable(server.getServer(), id),
                (pl, r) -> pl == null ? List.of() : FinalBoss.extraLoot(server.getServer(), pl.getUUID())));
        fight.tick(server, worldPosition);
        state = State.ACTIVE;
        emptyTicks = 0;
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState blockState, RuptureAltarBlockEntity altar) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (altar.state == State.COOLDOWN) {
            if (server.getGameTime() >= altar.readyAt) {
                altar.state = State.READY;
            }
            return;
        }
        if (altar.state != State.ACTIVE || altar.echo == null || altar.fight == null) {
            return;
        }
        if (altar.echo.isDeadOrDying()) {
            altar.victory(server);
        } else if (altar.echo.isRemoved()) {
            altar.abandon();
        } else if (server.getGameTime() % 20 == 0) {
            altar.watch(server);
        }
    }

    private void victory(ServerLevel server) {
        // le butin (couronne comprise) est remis avant l'enregistrement de la défaite, dans le même tick
        List<UUID> winners = fight.finish(server);
        for (UUID id : winners) {
            // absent à la victoire : la couronne d'une première défaite part au Relais postal
            if (server.getServer().getPlayerList().getPlayer(id) == null) {
                List<ItemStack> crown = FinalBoss.extraLoot(server.getServer(), id);
                if (!crown.isEmpty()) {
                    LootDelivery.give(server.getServer(), id, crown, Texts.tr("city.toast.boss"));
                }
            }
            FinalBoss.defeated(server.getServer(), id);
        }
        fight = null;
        echo = null;
        state = State.COOLDOWN;
        readyAt = server.getGameTime() + CityConfig.ALTAR_REARM_TICKS.get();
    }

    /** Sans joueur proche, l'Écho dort ; trop longtemps, le combat est effacé sans rien donner. */
    private void watch(ServerLevel server) {
        double radius = CityConfig.ALTAR_EMPTY_RADIUS.get();
        boolean someone = server.players().stream().anyMatch(p -> !p.isSpectator() && p.isAlive()
                && p.distanceToSqr(worldPosition.getCenter()) <= radius * radius);
        if (someone) {
            if (echo.isNoAi()) {
                echo.setNoAi(false);
            }
            emptyTicks = 0;
            fight.tick(server, worldPosition);
        } else {
            echo.setNoAi(true);
            fight.bar().removeAllPlayers();
            emptyTicks += 20;
            if (emptyTicks >= CityConfig.ALTAR_RESET_AFTER_EMPTY_TICKS.get()) {
                abandon();
            }
        }
    }

    private void abandon() {
        if (fight != null) {
            fight.discard();
            fight = null;
        }
        if (echo != null) {
            echo.discard();
            echo = null;
        }
        emptyTicks = 0;
        state = State.READY;
    }

    @Override
    public void setRemoved() {
        abandon();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        abandon();
        super.onChunkUnloaded();
    }
}
