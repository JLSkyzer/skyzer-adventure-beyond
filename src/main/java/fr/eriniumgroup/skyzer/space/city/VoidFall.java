package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.block.LightBridgeSegmentBlock;
import fr.eriniumgroup.skyzer.space.city.layout.CityAnchors;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Le vide de la Cité. Un joueur qui tombe meurt, mais sur sa dernière position sûre : son cadavre et ses objets restent
 * récupérables. Les montures et compagnons ne tombent jamais pour de bon : ils sont reposés sur une île. Une arrivée
 * (atterrisseur, portail, commande) au-dessus du vide est reportée sur l'aire d'atterrissage du Palais.
 *
 * <p>Actif dès que la dimension existe, même Cité coupée : le générateur d'îles, lui, ne se coupe pas.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class VoidFall {

    /** Dessus plat de l'île du Palais, hors de l'emprise de la structure et des ponts. */
    public static final BlockPos LANDING = new BlockPos(56, CityAnchors.TOP_Y + 1, 12);
    private static final String LAST_SAFE = "skyzer_beyond:last_safe";

    private VoidFall() {}

    private static int killY() {
        return CityConfig.VOID_KILL_Y.get();
    }

    private static boolean solidBelow(ServerPlayer p) {
        BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
        BlockState s = p.level().getBlockState(below);
        // un pont allumé peut être éteint par le staff : ce n'est pas un refuge
        return !(s.getBlock() instanceof LightBridgeSegmentBlock) && s.isFaceSturdy(p.level(), below, Direction.UP);
    }

    public static void tick(ServerPlayer p) {
        if (p.level().dimension() != SkyzerDimensions.FROZEN_CITY || p.isCreative() || p.isSpectator() || !p.isAlive()) {
            return;
        }
        CompoundTag data = p.getPersistentData();
        if (p.tickCount % 20 == 0 && p.onGround() && !p.isPassenger() && solidBelow(p)) {
            data.putLong(LAST_SAFE, p.blockPosition().asLong());
        }
        if (p.getY() >= killY()) {
            return;
        }
        BlockPos safe = data.contains(LAST_SAFE) ? BlockPos.of(data.getLong(LAST_SAFE)) : LANDING;
        Entity vehicle = p.getVehicle();
        p.stopRiding();
        if (vehicle != null && !(vehicle instanceof Player)) {
            rescue(vehicle, safe);
        }
        p.teleportTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
        p.setDeltaMovement(0, 0, 0);
        p.resetFallDistance();
        p.hurt(p.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
    }

    private static void rescue(Entity e, BlockPos to) {
        e.ejectPassengers();
        e.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
        e.setDeltaMovement(0, 0, 0);
        e.resetFallDistance();
    }

    /** Vrai si la colonne sous l'entité n'a aucun bloc (charge le chunk d'arrivée du joueur, déjà demandé par lui). */
    public static boolean overVoid(ServerLevel level, double x, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        level.getChunk(bx >> 4, bz >> 4);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) <= level.getMinBuildHeight();
    }

    /** Arrivée dans la Cité : jamais au-dessus du vide. */
    public static void arrive(ServerPlayer p) {
        if (p.level().dimension() != SkyzerDimensions.FROZEN_CITY || p.isCreative() || p.isSpectator()
                || !overVoid(p.serverLevel(), p.getX(), p.getZ())) {
            return;
        }
        Entity vehicle = p.getRootVehicle();
        double y = Math.max(p.getY(), LANDING.getY());
        if (vehicle != p) {
            // l'atterrisseur descend avec son passager
            vehicle.teleportTo(LANDING.getX() + 0.5, y, LANDING.getZ() + 0.5);
        } else {
            p.teleportTo(LANDING.getX() + 0.5, y, LANDING.getZ() + 0.5);
        }
        p.resetFallDistance();
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) {
            return;
        }
        // l'atterrisseur d'Ad Astra monte le joueur après le changement de dimension : on revérifie un court moment
        if (p.level().dimension() == SkyzerDimensions.FROZEN_CITY && p.tickCount % 10 == 0
                && p.getVehicle() instanceof earth.terrarium.adastra.common.entities.vehicles.Lander) {
            arrive(p);
        }
        tick(p);
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getTo() == SkyzerDimensions.FROZEN_CITY && e.getEntity() instanceof ServerPlayer p) {
            p.getPersistentData().remove(LAST_SAFE);
            p.server.execute(() -> arrive(p));
        }
    }

    /** Montures et compagnons apprivoisés : jamais perdus dans le vide. */
    @SubscribeEvent
    public static void companions(LivingEvent.LivingTickEvent e) {
        LivingEntity mob = e.getEntity();
        if (mob.level().isClientSide || mob instanceof Player
                || mob.level().dimension() != SkyzerDimensions.FROZEN_CITY || mob.getY() >= killY()) {
            return;
        }
        boolean owned = mob instanceof OwnableEntity o && o.getOwnerUUID() != null || mob.hasCustomName();
        if (owned && !mob.isVehicle()) {
            rescue(mob, LANDING);
        }
    }
}
