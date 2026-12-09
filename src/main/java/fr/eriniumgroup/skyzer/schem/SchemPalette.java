package fr.eriniumgroup.skyzer.schem;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Palette d'un {@code .schem} résolue en états de blocs. Bloc inconnu : bloc de repli ; bloc connu mais propriété inconnue :
 * état par défaut du bloc. Dans les deux cas un seul avertissement par identifiant ({@link MissingBlocks}).
 */
public final class SchemPalette {

    private static final String AIR = "minecraft:air", VOID = "minecraft:structure_void";

    private final BlockState[] states;
    private final boolean[] air, voids;

    private SchemPalette(BlockState[] states, boolean[] air, boolean[] voids) {
        this.states = states;
        this.air = air;
        this.voids = voids;
    }

    public static SchemPalette resolve(List<String> palette, HolderLookup<Block> blocks, BlockState fallback, MissingBlocks report) {
        int n = palette.size();
        BlockState[] states = new BlockState[n];
        boolean[] air = new boolean[n], voids = new boolean[n];
        for (int i = 0; i < n; i++) {
            String text = palette.get(i);
            String id = text.indexOf('[') >= 0 ? text.substring(0, text.indexOf('[')) : text;
            air[i] = id.equals(AIR) || id.equals("minecraft:cave_air") || id.equals("minecraft:void_air");
            voids[i] = id.equals(VOID);
            states[i] = resolveOne(text, id, blocks, fallback, report);
        }
        return new SchemPalette(states, air, voids);
    }

    private static BlockState resolveOne(String text, String id, HolderLookup<Block> blocks, BlockState fallback, MissingBlocks report) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !BuiltInRegistries.BLOCK.containsKey(rl)) {
            report.report(id, "la palette");
            return fallback;
        }
        try {
            return BlockStateParser.parseForBlock(blocks, text, false).blockState();
        } catch (CommandSyntaxException e) {
            report.report(text, "la palette (propriété inconnue)");
            return BuiltInRegistries.BLOCK.get(rl).defaultBlockState();
        }
    }

    public BlockState state(int index) {
        return states[index];
    }

    public boolean isAir(int index) {
        return air[index];
    }

    public boolean isVoid(int index) {
        return voids[index];
    }

    public int size() {
        return states.length;
    }

    /** Palette résolue avec le registre de blocs et le bloc de repli courants. */
    public static SchemPalette forFile(SchemFile file) {
        ResourceLocation fb = ResourceLocation.tryParse(SchemConfig.fallbackId());
        Block fallback = fb != null && BuiltInRegistries.BLOCK.containsKey(fb) ? BuiltInRegistries.BLOCK.get(fb) : net.minecraft.world.level.block.Blocks.STONE;
        return resolve(file.palette(), BuiltInRegistries.BLOCK.asLookup(), fallback.defaultBlockState(), MissingBlocks.shared());
    }
}
