package fr.eriniumgroup.skyzer.dev;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Aides côté serveur des films lot7 à lot9 : caméra, créatures posées, structures du vrai monde. */
final class FilmWorld {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");

    private FilmWorld() {}

    /** Heure et météo figées, aucune apparition en plus, inventaire gardé. */
    static void calme(ServerPlayer dev, long heure) {
        var server = dev.server;
        for (ServerLevel level : server.getAllLevels()) {
            GameRules rules = level.getGameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            rules.getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
            rules.getRule(GameRules.RULE_DOINSOMNIA).set(false, server);
            // les retours de commande du film couvriraient la moitié de l'image
            rules.getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, server);
            rules.getRule(GameRules.RULE_LOGADMINCOMMANDS).set(false, server);
            rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, server);
        }
        server.overworld().setDayTime(heure);
        server.overworld().setWeatherParameters(1_000_000, 0, false, false);
    }

    /** Téléporte le joueur (pieds en {@code pos}) en regardant {@code cible}. */
    static void camera(ServerPlayer dev, ServerLevel level, Vec3 pos, Vec3 cible) {
        double dx = cible.x - pos.x, dy = cible.y - pos.y - 1.62, dz = cible.z - pos.z;
        float yaw = (float) (Mth.atan2(dz, dx) * 180 / Math.PI) - 90;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
        dev.teleportTo(level, pos.x, pos.y, pos.z, yaw, pitch);
    }

    static <T extends net.minecraft.world.entity.Entity> T poser(ServerLevel level, String id, double x, double y,
                                                                 double z, float yaw, boolean ia) {
        @SuppressWarnings("unchecked")
        EntityType<T> type = (EntityType<T>) ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));
        T e = type.create(level);
        if (e == null) {
            throw new IllegalStateException("entité non créée : " + id);
        }
        e.moveTo(x, y, z, yaw, 0);
        if (e instanceof Mob m) {
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, y, z)), MobSpawnType.COMMAND,
                    null, null);
            m.setNoAi(!ia);
            m.setPersistenceRequired();
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
            m.setBaby(false);
        }
        level.addFreshEntity(e);
        return e;
    }

    /** Le départ de la structure du mod la plus proche, cherché comme {@code /locate} ; {@code null} sinon. */
    static StructureStart trouver(ServerLevel level, String path, BlockPos depuis) {
        Holder<Structure> structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(
                ResourceKey.create(Registries.STRUCTURE, new ResourceLocation("skyzer_beyond", path)));
        long debut = System.currentTimeMillis();
        Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(structure), depuis, 100, false);
        if (found == null) {
            LOG.warn("[film] CONSTAT structure introuvable : {} depuis {}", path, depuis);
            return null;
        }
        BlockPos at = found.getFirst();
        StructureStart start = level.getChunk(at.getX() >> 4, at.getZ() >> 4).getStartForStructure(structure.value());
        if (start == null || !start.isValid()) {
            LOG.warn("[film] CONSTAT départ de structure absent : {} en {}", path, at);
            return null;
        }
        // tous les chunks de l'emprise sont générés avant de filmer
        BoundingBox box = start.getBoundingBox();
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) {
            for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                level.getChunk(cx, cz);
            }
        }
        LOG.info("[film] structure {} : emprise {} ({} x {} x {}), biome {}, recherche {} ms", path, box,
                box.getXSpan(), box.getYSpan(), box.getZSpan(),
                level.getBiome(box.getCenter()).unwrapKey().map(k -> k.location().toString()).orElse("?"),
                System.currentTimeMillis() - debut);
        return start;
    }

    /** Vue plongeante sur une emprise, depuis la diagonale {@code (sx, sz)}, au-dessus du relief. */
    static void survol(ServerPlayer dev, ServerLevel level, BoundingBox box, int sx, int sz, double recul) {
        Vec3 centre = Vec3.atCenterOf(box.getCenter());
        double span = Math.max(box.getXSpan(), box.getZSpan());
        double d = (span * 0.55 + 7) * recul;
        double x = centre.x + sx * d, z = centre.z + sz * d;
        int sol = level.getChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)
                .getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x) & 15, Mth.floor(z) & 15);
        double y = Math.max(box.maxY() + 3 + d * 0.45, sol + 4);
        camera(dev, level, new Vec3(x, y, z), new Vec3(centre.x, box.minY() + box.getYSpan() * 0.35, centre.z));
    }
}
