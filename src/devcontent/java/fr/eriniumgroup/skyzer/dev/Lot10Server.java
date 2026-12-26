package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.crew.contract.CrewContracts;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewChat;
import fr.eriniumgroup.skyzer.crew.CrewResult;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainContent;
import fr.eriniumgroup.skyzer.domain.DomainPlots;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Préparation côté serveur du film lot10 (M18 à M20), étapes {@code /skzfilm l10_*}. */
final class Lot10Server {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    /** Terrain aplani, en chunks autour de la Balise. */
    private static final int WEST = -2, EAST = 8, NORTH = -3, SOUTH = 2;

    /** Coin du chunk de la Balise, à hauteur de pieds. */
    private static BlockPos o = BlockPos.ZERO;

    private Lot10Server() {}

    static BooleanSupplier step(ServerPlayer dev, String name) {
        Runnable r = switch (name) {
            case "l10_monde" -> () -> monde(dev);
            case "l10_vue_maison" -> () -> vue(dev, 34, 16, 40, 6, 2, 2);
            case "l10_equipage" -> () -> equipage(dev);
            case "l10_reponses" -> () -> {
                CrewChat.send(bot(dev, "Lyra"), "J'arrive, j'apporte les coffres !");
                CrewChat.send(bot(dev, "Orin"), "Je m'occupe du toit.");
            };
            case "l10_balise" -> () -> {
                dev.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, dev.getBoundingBox().inflate(96)).forEach(net.minecraft.world.entity.Entity::discard);
                dev.getInventory().clearContent();
                dev.getInventory().setItem(0, new ItemStack(DomainContent.BEACON_ITEM.get()));
                dev.inventoryMenu.broadcastChanges();
                camera(dev, 8.5, 0, 13.5, 8.5, -.5, 8.5);
            };
            case "l10_viser" -> () -> camera(dev, 8.5, 0, 13.5, 8.5, -.5, 8.5);
            case "l10_vue_domaine" -> () -> vue(dev, 40, 34, 58, 8, 0, 4);
            case "l10_materiaux" -> () -> materiaux(dev);
            case "l10_vue_mur" -> () -> vue(dev, 8.5, 11, 22, 8.5, -1, 33);
            case "l10_tnt" -> () -> tnt(dev);
            case "l10_chez_nox" -> () -> camera(dev, 6 * 16 + 8.5, 0, 14.5, 6 * 16 + 8.5, .5, 11);
            case "l10_parcelle" -> () -> {
                dev.getInventory().clearContent();
                dev.getInventory().setItem(0, item("minecraft:barrel", 8));
                dev.inventoryMenu.broadcastChanges();
                camera(dev, 5 * 16 + 8.5, 0, 28.5, 5 * 16 + 8.5, 0, 24.5);
            };
            case "l10_hors_parcelle" -> () -> camera(dev, 6 * 16 + 8.5, 0, 24.5, 6 * 16 + 8.5, -.5, 21.5);
            case "l10_chez_soi" -> () -> camera(dev, 12.5, 0, 14.5, 8.5, .5, 8.5);
            case "l10_vue_fin" -> () -> vue(dev, 56, 62, 66, 56, 0, 6);
            default -> throw new IllegalArgumentException("étape de film inconnue : " + name);
        };
        return () -> {
            r.run();
            return true;
        };
    }

    private static ServerPlayer bot(ServerPlayer dev, String name) {
        return FilmServer.bot(dev.server.overworld(), name);
    }

    private static ItemStack item(String id, int n) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), n);
    }

    private static Vec3 at(double x, double y, double z) {
        return new Vec3(o.getX() + x, o.getY() + y, o.getZ() + z);
    }

    private static void camera(ServerPlayer dev, double x, double y, double z, double tx, double ty, double tz) {
        FilmWorld.camera(dev, dev.server.overworld(), at(x, y, z), at(tx, ty, tz));
    }

    /** Vue de haut : la caméra vole. */
    private static void vue(ServerPlayer dev, double x, double y, double z, double tx, double ty, double tz) {
        dev.setGameMode(GameType.SPECTATOR);
        camera(dev, x, y, z, tx, ty, tz);
    }

    private static void ok(CrewResult r) {
        if (!r.ok()) {
            throw new IllegalStateException("refus : " + r.key());
        }
    }

    private static DomainResult ok(DomainResult r) {
        if (!r.ok()) {
            throw new IllegalStateException("refus : " + r.key());
        }
        return r;
    }

    // ---------------------------------------------------------------- décor

    private static void monde(ServerPlayer dev) {
        FilmWorld.calme(dev, 2500);
        ServerLevel level = dev.server.overworld();
        o = terrain(level);
        dev.setGameMode(GameType.SPECTATOR);
        maison(level, "plains_medium_house_1", 3, -12);
        maison(level, "plains_small_house_2", 6 * 16 + 5, -4);
        maison(level, "plains_small_house_4", 5 * 16 + 5, 17);
        int[][] arbres = {{-9, -8}, {-12, 14}, {22, -10}, {26, 10}, {-6, 27}, {5 * 16 + 1, -9}, {7 * 16 + 10, -6}, {7 * 16 + 9, 20}};
        for (int i = 0; i < arbres.length; i++) {
            arbre(level, arbres[i][0], arbres[i][1], i % 3 == 0);
        }
        int[][] lampes = {{2, 11}, {14, 11}, {6 * 16 + 2, 14}, {6 * 16 + 14, 14}};
        for (int[] l : lampes) {
            bloc(level, l[0], 0, l[1], Blocks.OAK_FENCE);
            bloc(level, l[0], 1, l[1], Blocks.OAK_FENCE);
            level.setBlock(BlockPos.containing(at(l[0], 2, l[1])), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);
        }
        // deux haies de bouleau, une de chaque côté de la future frontière sud
        for (int x = 0; x <= 16; x++) {
            for (int z : new int[]{29, 34}) {
                bloc(level, x, 0, z, Blocks.BIRCH_PLANKS);
                bloc(level, x, 1, z, x % 4 == 0 ? Blocks.BIRCH_PLANKS : Blocks.BIRCH_FENCE);
            }
        }
        BlockPos coffre = BlockPos.containing(at(6 * 16 + 8, 0, 11));
        level.setBlock(coffre, Blocks.CHEST.defaultBlockState(), 3);
        EconomyService eco = EconomyService.get(dev.server);
        eco.credit(dev.getUUID(), 3_000_000, TxType.REWARD, "film");
        for (String n : List.of("Lyra", "Orin", "Nox")) {
            ServerPlayer b = bot(dev, n);
            b.setGameMode(GameType.SURVIVAL);
            b.setInvulnerable(true);
            eco.credit(b.getUUID(), 200_000, TxType.REWARD, "film");
        }
        poser(bot(dev, "Lyra"), 5.5, 13.5, 180);
        poser(bot(dev, "Orin"), 11.5, 14.5, 180);
        poser(bot(dev, "Nox"), 6 * 16 + 12.5, 12.5, 60);
        DomainService domains = DomainService.get(dev.server);
        BlockPos chezNox = BlockPos.containing(at(6 * 16 + 3, 0, 8));
        ok(domains.staffGive(fr.eriniumgroup.skyzer.domain.DomainOwner.player(bot(dev, "Nox").getUUID()), level, chezNox));
        Domain d = domains.homesOf(bot(dev, "Nox").getUUID()).get(0);
        ServerPlayer nox = bot(dev, "Nox");
        ok(DomainPlots.create(domains, nox, d, BlockPos.containing(at(5 * 16 + 1, -4, 16)), BlockPos.containing(at(5 * 16 + 14, 12, 30)), "La Boutique"));
        Plot p = d.plots().values().iterator().next();
        ok(DomainPlots.offer(domains, nox, d, p, Plot.Offer.RENT, 5_000, 4, 10_000));
        LOG.info("[film] décor en {}", o);
    }

    private static void poser(ServerPlayer bot, double x, double z, float yaw) {
        Vec3 v = at(x, 0, z);
        bot.teleportTo(bot.serverLevel(), v.x, v.y, v.z, yaw, 0);
        bot.setYHeadRot(yaw);
    }

    private static void bloc(ServerLevel level, int x, int y, int z, Block b) {
        BlockPos p = BlockPos.containing(at(x, y, z));
        level.setBlock(p, Block.updateFromNeighbourShapes(b.defaultBlockState(), level, p), 3);
    }

    private static void maison(ServerLevel level, String id, int x, int z) {
        var t = level.getStructureManager().getOrCreate(new ResourceLocation("village/plains/houses/" + id));
        LOG.info("[film] {} : {}", id, t.getSize());
        BlockPos p = BlockPos.containing(at(x, -1, z));
        p = t.getZeroPositionWithTransform(p, net.minecraft.world.level.block.Mirror.NONE, Rotation.CLOCKWISE_180);
        t.placeInWorld(level, p, p, new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_180).addProcessor(JigsawReplacementProcessor.INSTANCE), level.random, 2);
    }

    private static void arbre(ServerLevel level, int x, int z, boolean grand) {
        level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(grand ? TreeFeatures.FANCY_OAK : TreeFeatures.OAK)
                .place(level, level.getChunkSource().getGenerator(), level.random, BlockPos.containing(at(x, 0, z)));
    }

    /** L'endroit le plus plat autour du point d'apparition, aplani en pente douce sur les bords. */
    private static BlockPos terrain(ServerLevel level) {
        var gen = level.getChunkSource().getGenerator();
        var state = level.getChunkSource().randomState();
        Map<Long, Integer> seen = new HashMap<>();
        BlockPos spawn = level.getSharedSpawnPos();
        int bx = 0, bz = 0, best = Integer.MAX_VALUE;
        for (int cx = -120; cx <= 120; cx += 3) {
            for (int cz = -120; cz <= 120; cz += 3) {
                if (!plaine(level, (spawn.getX() >> 4) + cx, (spawn.getZ() >> 4) + cz)) {
                    continue;
                }
                int min = 999, max = 0;
                for (int x = WEST; x <= EAST + 1 && max - min < best; x++) {
                    for (int z = NORTH; z <= SOUTH + 1; z++) {
                        int wx = (spawn.getX() >> 4) + cx + x, wz = (spawn.getZ() >> 4) + cz + z;
                        int y = seen.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(wx, wz),
                                k -> gen.getBaseHeight(wx << 4, wz << 4, Heightmap.Types.WORLD_SURFACE_WG, level, state));
                        min = Math.min(min, y);
                        max = Math.max(max, y);
                    }
                }
                if (min > level.getSeaLevel() + 1 && max - min < best) {
                    best = max - min;
                    bx = (spawn.getX() >> 4) + cx;
                    bz = (spawn.getZ() >> 4) + cz;
                }
            }
        }
        int x0 = (bx + WEST) << 4, x1 = ((bx + EAST) << 4) + 15, z0 = (bz + NORTH) << 4, z1 = ((bz + SOUTH) << 4) + 15;
        int h = level.getChunk(bx, bz).getHeight(Heightmap.Types.OCEAN_FLOOR, 8, 8) + 1;
        LOG.info("[film] terrain en chunk {}, {} : dénivelé {}, hauteur {}, biome {}", bx, bz, best, h,
                level.getBiome(new BlockPos(bx << 4, h, bz << 4)).unwrapKey().map(k -> k.location().toString()).orElse("?"));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                var chunk = level.getChunk(x >> 4, z >> 4);
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                int ground = top;
                while (ground > 50 && !level.getBlockState(p.set(x, ground, z)).is(net.minecraft.tags.BlockTags.DIRT)) {
                    ground--;
                }
                int edge = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                double k = Math.min(1, edge / 14.0);
                int to = (int) Math.round(ground + (h - 1 - ground) * k * k * (3 - 2 * k));
                for (int y = top; y > to; y--) {
                    level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
                for (int y = Math.min(ground, to - 3); y < to; y++) {
                    level.setBlock(p.set(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
                }
                level.setBlock(p.set(x, to, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                if (edge < 14 && level.random.nextInt(9) == 0) {
                    level.setBlock(p.set(x, to + 1, z), Blocks.GRASS.defaultBlockState(), 2);
                }
            }
        }
        return new BlockPos(bx << 4, h, bz << 4);
    }

    /** La plaine doit couvrir tout le terrain, un peu au-delà compris. */
    private static boolean plaine(ServerLevel level, int cx, int cz) {
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        for (int x = WEST - 2; x <= EAST + 3; x += 3) {
            for (int z = NORTH - 3; z <= SOUTH + 4; z += 3) {
                if (!source.getNoiseBiome((cx + x) * 4, 16, (cz + z) * 4, sampler).is(net.minecraft.world.level.biome.Biomes.PLAINS)) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- étapes

    private static void equipage(ServerPlayer dev) {
        CrewService crews = CrewService.get(dev.server);
        Crew c = crews.of(dev.getUUID()).orElseThrow(() -> new IllegalStateException("Équipage non fondé"));
        for (String n : List.of("Lyra", "Orin")) {
            ServerPlayer b = bot(dev, n);
            ok(crews.invite(dev, b.getUUID(), n));
            ok(crews.join(b, c.id()));
        }
        CrewContracts.get(dev.server).startForTest(crews.of(dev.getUUID()).orElseThrow(), new ContractDraft(SkyzerOrder.SEVE,
                ContractPeriod.WEEKLY, ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 40, Difficulty.EASY, false, 1));
        CrewContracts.onProgress(bot(dev, "Lyra"), ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 24);
        CrewContracts.onProgress(dev, ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 17);
    }

    private static void materiaux(ServerPlayer dev) {
        dev.getInventory().clearContent();
        dev.getInventory().add(item("botania:manasteel_ingot", 24));
        dev.getInventory().add(item("create:brass_ingot", 24));
        dev.getInventory().add(item("ad_astra:steel_ingot", 48));
        dev.getInventory().add(item("create:precision_mechanism", 4));
        dev.inventoryMenu.broadcastChanges();
    }

    /** Une rangée de TNT allumée par Nox juste derrière la frontière sud. */
    private static void tnt(ServerPlayer dev) {
        ServerLevel level = dev.server.overworld();
        for (int x = 1; x <= 15; x += 3) {
            Vec3 v = at(x + .5, 0, 32.5);
            PrimedTnt t = new PrimedTnt(level, v.x, v.y, v.z, bot(dev, "Nox"));
            t.setDeltaMovement(Vec3.ZERO);
            t.setFuse(50 + x * 2);
            level.addFreshEntity(t);
        }
    }
}
