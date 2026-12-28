package fr.eriniumgroup.skyzer.schem;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;

/** Pièce de génération : un {@code .schem} posé, découpé chunk par chunk. */
public final class SchemPiece extends StructurePiece {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> MISSING_WARNED = ConcurrentHashMap.newKeySet();

    private final String schemName;
    private final BlockPos anchor;
    private final Rotation rotation;
    private final Mirror mirror;

    public SchemPiece(String schemName, SchemFile file, BlockPos anchor, Rotation rotation, Mirror mirror) {
        super(SchemContent.PIECE.get(), 0, SchemTransform.bounds(file, anchor, rotation, mirror));
        this.schemName = schemName;
        this.anchor = anchor;
        this.rotation = rotation;
        this.mirror = mirror;
    }

    public SchemPiece(CompoundTag tag) {
        super(SchemContent.PIECE.get(), tag);
        this.schemName = tag.getString("Schem");
        this.anchor = NbtUtils.readBlockPos(tag.getCompound("Anchor"));
        this.rotation = Rotation.valueOf(tag.getString("Rot"));
        this.mirror = Mirror.valueOf(tag.getString("Mir"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Schem", schemName);
        tag.put("Anchor", NbtUtils.writeBlockPos(anchor));
        tag.putString("Rot", rotation.name());
        tag.putString("Mir", mirror.name());
    }

    public String schemName() {
        return schemName;
    }

    public BlockPos anchor() {
        return anchor;
    }

    private BlockPos worldOf(SchemFile f, int x, int y, int z) {
        BlockPos o = f.offset();
        return anchor.offset(SchemTransform.apply(new BlockPos(o.getX() + x, o.getY() + y, o.getZ() + z), rotation, mirror));
    }

    /** Rejoue les repères de ce type là où la place est restée libre ; rend le nombre de repères rejoués. */
    public int replay(ServerLevel level, String type) {
        SchemFile f = SchemLibrary.get(schemName).orElse(null);
        int done = 0;
        for (SchemMarker m : f == null ? List.<SchemMarker>of() : f.markers()) {
            BlockPos pos = worldOf(f, m.pos().getX(), m.pos().getY(), m.pos().getZ());
            if (m.type().equals(type) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                SchemMarkers.apply(m, level, pos, rotation, level.random);
                done++;
            }
        }
        return done;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        Optional<SchemFile> opt = SchemLibrary.get(schemName);
        if (opt.isEmpty()) {
            if (MISSING_WARNED.add(schemName)) {
                LOGGER.error("[schem] file not found for world generation: {}", schemName);
            }
            return;
        }
        SchemFile f = opt.get();
        SchemPalette palette = f.resolvedPalette();
        // cases du fichier qui tombent dans la boîte du chunk : boîte du chunk ramenée dans le repère du fichier
        Rotation inv = switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
        BlockPos o = f.offset();
        int loX = Integer.MAX_VALUE, loZ = Integer.MAX_VALUE, hiX = Integer.MIN_VALUE, hiZ = Integer.MIN_VALUE;
        for (int cx : new int[]{chunkBox.minX(), chunkBox.maxX()}) {
            for (int cz : new int[]{chunkBox.minZ(), chunkBox.maxZ()}) {
                BlockPos rel = SchemTransform.apply(SchemTransform.apply(new BlockPos(cx - anchor.getX(), 0, cz - anchor.getZ()), inv, Mirror.NONE),
                        Rotation.NONE, mirror);
                loX = Math.min(loX, rel.getX() - o.getX());
                hiX = Math.max(hiX, rel.getX() - o.getX());
                loZ = Math.min(loZ, rel.getZ() - o.getZ());
                hiZ = Math.max(hiZ, rel.getZ() - o.getZ());
            }
        }
        loX = Math.max(0, loX);
        loZ = Math.max(0, loZ);
        hiX = Math.min(f.width() - 1, hiX);
        hiZ = Math.min(f.length() - 1, hiZ);
        for (int y = 0; y < f.height(); y++) {
            for (int z = loZ; z <= hiZ; z++) {
                for (int x = loX; x <= hiX; x++) {
                    BlockPos pos = worldOf(f, x, y, z);
                    if (!chunkBox.isInside(pos)) {
                        continue;
                    }
                    int idx = f.paletteIndexAt(x, y, z);
                    if (palette.isVoid(idx)) {
                        continue;
                    }
                    if (palette.isAir(idx)) {
                        if (!level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    } else {
                        BlockState s = palette.state(idx).mirror(mirror).rotate(rotation);
                        level.setBlock(pos, s, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        for (SchemBlockEntity be : f.blockEntities()) {
            BlockPos pos = worldOf(f, be.pos().getX(), be.pos().getY(), be.pos().getZ());
            if (!chunkBox.isInside(pos)) {
                continue;
            }
            CompoundTag tag = be.data().copy();
            tag.putString("id", be.id());
            tag.putInt("x", pos.getX());
            tag.putInt("y", pos.getY());
            tag.putInt("z", pos.getZ());
            BlockEntity existing = level.getBlockEntity(pos);
            if (existing != null) {
                existing.load(tag);
            } else {
                BlockEntity created = BlockEntity.loadStatic(pos, level.getBlockState(pos), tag);
                if (created != null) {
                    level.getChunk(pos).setBlockEntity(created);
                }
            }
        }
        for (SchemEntity se : f.entities()) {
            Vec3 rel = new Vec3(o.getX() + se.pos().x, o.getY() + se.pos().y, o.getZ() + se.pos().z);
            Vec3 t = SchemTransform.apply(rel, rotation, mirror);
            Vec3 at = new Vec3(anchor.getX() + t.x, anchor.getY() + t.y, anchor.getZ() + t.z);
            if (!chunkBox.isInside(BlockPos.containing(at))) {
                continue;
            }
            CompoundTag tag = se.data().copy();
            tag.putString("id", se.id());
            ListTag p = new ListTag();
            p.add(DoubleTag.valueOf(at.x));
            p.add(DoubleTag.valueOf(at.y));
            p.add(DoubleTag.valueOf(at.z));
            tag.put("Pos", p);
            tag.remove("UUID");
            EntityType.create(tag, level.getLevel()).ifPresent(e -> {
                e.moveTo(at.x, at.y, at.z, e.rotate(rotation), e.getXRot());
                level.addFreshEntityWithPassengers(e);
            });
        }
        for (SchemMarker m : f.markers()) {
            BlockPos pos = worldOf(f, m.pos().getX(), m.pos().getY(), m.pos().getZ());
            if (chunkBox.isInside(pos)) {
                SchemMarkers.apply(m, level, pos, rotation, random);
            }
        }
    }
}
