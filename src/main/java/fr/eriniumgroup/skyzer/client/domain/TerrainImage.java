package fr.eriniumgroup.skyzer.client.domain;

import com.mojang.blaze3d.platform.NativeImage;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.web.WebAvatars;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.io.IOException;

/** Fond de la carte des Domaines : un point pour quatre blocs, aux couleurs des cartes du jeu (E7.1). */
public final class TerrainImage {

    private static final int PER_CHUNK = 8;
    private static final int MAX_CHUNKS = 33;

    private TerrainImage() {}

    /** À appeler sur le fil de rendu. Chunk inconnu du client : transparent. */
    public static byte[] png(int chunkX, int chunkZ, int chunks) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || Minecraft.getInstance().player == null || chunks < 1 || chunks > MAX_CHUNKS) {
            return WebAvatars.BLANK;
        }
        int ceiling = level.dimensionType().hasCeiling() ? Minecraft.getInstance().player.getBlockY() + 1 : Integer.MAX_VALUE;
        try (NativeImage img = new NativeImage(chunks * PER_CHUNK, chunks * PER_CHUNK, true)) {
            for (int cx = 0; cx < chunks; cx++) {
                for (int cz = 0; cz < chunks; cz++) {
                    LevelChunk c = level.getChunkSource().getChunk(chunkX + cx, chunkZ + cz, ChunkStatus.FULL, false);
                    if (c != null) {
                        draw(img, level, c, cx * PER_CHUNK, cz * PER_CHUNK, ceiling);
                    }
                }
            }
            return img.asByteArray();
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] carte des Domaines non dessinée", e);
            return WebAvatars.BLANK;
        }
    }

    private static void draw(NativeImage img, ClientLevel level, LevelChunk chunk, int left, int top, int ceiling) {
        int step = 16 / PER_CHUNK;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int px = 0; px < PER_CHUNK; px++) {
            int above = Integer.MIN_VALUE;
            for (int pz = 0; pz < PER_CHUNK; pz++) {
                int x = chunk.getPos().getMinBlockX() + px * step, z = chunk.getPos().getMinBlockZ() + pz * step;
                int y = Math.min(ceiling, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15));
                BlockState s = chunk.getBlockState(pos.set(x, y, z));
                while (y > level.getMinBuildHeight() && s.getMapColor(level, pos) == MapColor.NONE) {
                    s = chunk.getBlockState(pos.set(x, --y, z));
                }
                MapColor color = s.getMapColor(level, pos);
                if (color != MapColor.NONE) {
                    MapColor.Brightness light = above == Integer.MIN_VALUE || y == above ? MapColor.Brightness.NORMAL
                            : y > above ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
                    img.setPixelRGBA(left + px, top + pz, color.calculateRGBColor(light));
                }
                above = y;
            }
        }
    }
}
