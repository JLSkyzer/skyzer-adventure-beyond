package fr.eriniumgroup.skyzer.schem;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.registries.RegistryObject;

/** Enregistrements du système {@code .schem} : type de structure et type de pièce. */
public final class SchemContent {

    public static final RegistryObject<StructureType<SchemStructure>> STRUCTURE =
            ModRegistries.STRUCTURE_TYPES.register("schem", () -> () -> SchemStructure.CODEC);
    public static final RegistryObject<StructurePieceType> PIECE =
            ModRegistries.STRUCTURE_PIECES.register("schem_piece", () -> (StructurePieceType.ContextlessType) SchemPiece::new);

    private SchemContent() {}

    /** Force le chargement de la classe pendant la construction du mod, avant la fin des enregistrements. */
    public static void init() {}
}
