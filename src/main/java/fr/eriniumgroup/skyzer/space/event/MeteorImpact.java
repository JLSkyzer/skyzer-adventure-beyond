package fr.eriniumgroup.skyzer.space.event;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.essentials.rtp.ClaimCheck;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.space.SpaceConfig;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Impact : dans un terrain revendiqué ou une zone protégée, aucun bloc n'est touché et la Fusionite tombe en objets.
 * Ailleurs, un petit cratère dans le seul sol naturel de la Lune, case par case : le bord ne déborde ni sur un voisin protégé ni sur un chunk absent.
 */
public final class MeteorImpact {

    /** Le sol tel que le monde le crée : une base n'en est pas faite, elle ne se troue pas. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, SkyzerBeyond.id("meteor_ground"));

    private MeteorImpact() {}

    private static boolean guarded(ServerLevel level, BlockPos pos) {
        return ZoneService.get(level.getServer()).isProtected(level, pos)
                || ClaimCheck.current().isClaimed(level.dimension(), new ChunkPos(pos));
    }

    public static void impact(ServerLevel level, BlockPos pos, RandomSource random) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT, 2f, 0.7f);
        if (guarded(level, pos)) {
            int min = SpaceConfig.METEOR_FUSIONITE_MIN.get();
            int max = Math.max(min, SpaceConfig.METEOR_FUSIONITE_MAX.get());
            ItemStack stack = new ItemStack(SkyzerMaterials.RAW_FUSIONITE.get(), min + random.nextInt(max - min + 1));
            level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, stack));
            return;
        }
        int r = SpaceConfig.METEOR_CRATER.get();
        int bottom = pos.getY();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -r, -r), pos.offset(r, r, r))) {
            if (p.distSqr(pos) > r * r + 0.5 || !level.hasChunkAt(p) || !breakable(level, p) || guarded(level, p)) {
                continue;
            }
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (p.getX() == pos.getX() && p.getZ() == pos.getZ()) {
                bottom = Math.min(bottom, p.getY());
            }
        }
        int count = 1 + random.nextInt(3);
        BlockState meteorite = SpaceContent.FUSIONITE_METEORITE.get().defaultBlockState();
        BlockPos[] spots = {new BlockPos(pos.getX(), bottom, pos.getZ()), new BlockPos(pos.getX() + 1, bottom, pos.getZ()),
                new BlockPos(pos.getX(), bottom, pos.getZ() + 1)};
        for (int i = 0; i < count; i++) {
            if (level.hasChunkAt(spots[i]) && level.getBlockState(spots[i]).isAir() && !guarded(level, spots[i])) {
                level.setBlock(spots[i], meteorite, Block.UPDATE_ALL);
            }
        }
    }

    private static boolean breakable(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.is(GROUND);
    }
}
