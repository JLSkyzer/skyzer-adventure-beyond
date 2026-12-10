package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.mob.VoidRay;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Les Raies du vide naissent au-dessus du vide, où l'apparition par biome ne va jamais (elle part d'un bloc) : ce petit
 * tirage près des joueurs au bord d'une île, dans les chunks chargés, borné.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class CityMobs {

    private static final int PERIOD = 200;
    private static final int MAX_NEAR = 3;

    private CityMobs() {}

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % PERIOD != 0
                || !City.active() || p.level().dimension() != SkyzerDimensions.FROZEN_CITY) {
            return;
        }
        spawnRay(p.serverLevel(), p);
    }

    static void spawnRay(ServerLevel level, ServerPlayer p) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || p.isCreative() || p.isSpectator()
                || p.getRandom().nextInt(3) != 0 || !VoidRay.nearEdge(level, p.blockPosition())
                || level.getEntitiesOfClass(VoidRay.class, new AABB(p.blockPosition()).inflate(48)).size() >= MAX_NEAR) {
            return;
        }
        RandomSource r = p.getRandom();
        for (int attempt = 0; attempt < 8; attempt++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = 10 + r.nextDouble() * 14;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            if (!level.hasChunk(x >> 4, z >> 4)
                    || level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > level.getMinBuildHeight()) {
                continue;
            }
            VoidRay ray = CityContent.VOID_RAY.get().create(level);
            if (ray == null) {
                return;
            }
            ray.moveTo(x + 0.5, p.getY() + 4, z + 0.5, r.nextFloat() * 360, 0);
            if (level.noCollision(ray)) {
                level.addFreshEntity(ray);
                return;
            }
        }
    }
}
