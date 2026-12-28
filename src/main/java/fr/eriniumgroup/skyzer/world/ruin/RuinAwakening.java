package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.schem.SchemPiece;
import fr.eriniumgroup.skyzer.world.WorldConfig;
import fr.eriniumgroup.skyzer.world.miniboss.RestoredRuins;
import fr.eriniumgroup.skyzer.world.miniboss.RuinRestorationTracker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

/** Une Ruine désertée assez longtemps se réveille au passage suivant : ses Sentinelles reviennent, elle se restaure de nouveau. */
public final class RuinAwakening {

    private static final long DAY = 86_400_000L;

    private RuinAwakening() {}

    /** Appelé tant qu'un joueur s'y tient. */
    static void visit(RuinKey key, ServerPlayer p) {
        RuinTracker tracker = RuinTracker.get(p.server);
        long now = System.currentTimeMillis();
        int days = WorldConfig.RUIN_WAKE_DAYS.get();
        if (days > 0 && tracker.deserted(key, now, days * DAY)) {
            ServerLevel level = p.serverLevel();
            StructureStart start = level.structureManager().getStructureWithPieceAt(p.blockPosition(), RuinKey.RUINS);
            if (!start.isValid() || !loaded(level, start.getBoundingBox())) {
                return; // au prochain passage, la Ruine entière sera là
            }
            if (wake(level, start)) {
                p.sendSystemMessage(Texts.tr("ruins.awake"));
                level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.0F, 0.6F);
            }
        }
        tracker.visited(key, now);
    }

    /** Fait revenir les Sentinelles, s'il n'en reste aucune ; vrai si au moins un poste est de nouveau tenu. */
    public static boolean wake(ServerLevel level, StructureStart start) {
        AABB around = AABB.of(start.getBoundingBox()).inflate(4);
        if (!level.getEntitiesOfClass(LivingEntity.class, around,
                s -> s.isAlive() && s.getType().is(RuinRestorationTracker.SENTINELS)).isEmpty()) {
            return false;
        }
        int posts = 0;
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof SchemPiece schem) {
                posts += schem.replay(level, "sentinel");
            }
        }
        if (posts > 0) {
            RestoredRuins.get(level.getServer()).forget(level.dimension(), start.getChunkPos());
        }
        return posts > 0;
    }

    /** Blocs et entités : une Sentinelle pas encore chargée passerait pour morte. */
    private static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() - 4 >> 4; x <= box.maxX() + 4 >> 4; x++) {
            for (int z = box.minZ() - 4 >> 4; z <= box.maxZ() + 4 >> 4; z++) {
                if (!level.hasChunk(x, z) || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }
}
