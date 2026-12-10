package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.spawn.SpawnState;
import fr.eriniumgroup.skyzer.spawn.markers.Reperes;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Préparation côté serveur du film lot7 (M14, spawn et taverne, M13/M15 en relief), étapes {@code /skzfilm l7_*}. */
final class Lot7Server {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");

    private static StructureStart derniere;
    private static final List<Entity> SAUVAGES = new ArrayList<>();

    private Lot7Server() {}

    static BooleanSupplier step(ServerPlayer dev, String name) {
        ServerLevel level = dev.server.overworld();
        char fin = name.charAt(name.length() - 1);
        if (Character.isDigit(fin)) {
            int i = fin - '0';
            return switch (name.substring(0, name.length() - 1)) {
                case "l7_ruine" -> once(() -> ruine(dev, level, i));
                case "l7_ruine_autre" -> once(() -> {
                    if (derniere != null) {
                        FilmWorld.survol(dev, level, derniere.getBoundingBox(), -1, -1, 0.75);
                    }
                });
                case "l7_sauvage" -> once(() -> sauvage(dev, level, i));
                default -> throw new IllegalArgumentException("étape de film inconnue : " + name);
            };
        }
        return switch (name) {
            case "l7_monde" -> once(() -> monde(dev));
            case "l7_spawn" -> once(() -> spawn(dev, level, 1));
            case "l7_spawnh" -> once(() -> spawn(dev, level, -1));
            case "l7_taverne" -> once(() -> taverne(dev, level));
            case "l7_scene" -> once(() -> scene(level));
            case "l7_portraits" -> once(() -> portraits(level));
            case "l7_atelier" -> once(() -> atelier(dev, level));
            case "l7_enclos" -> once(() -> enclos(level));
            case "l7_planeur" -> once(() -> planeur(dev, level));
            case "l7_glaneur" -> once(() -> glaneur(dev, level));
            case "l7_lacher" -> once(() -> lacher(level));
            case "l7_nettoyer" -> once(() -> nettoyer(level));
            case "l7_geode" -> once(() -> geode(dev, level));
            default -> throw new IllegalArgumentException("étape de film inconnue : " + name);
        };
    }

    private static BooleanSupplier once(Runnable r) {
        return () -> {
            r.run();
            return true;
        };
    }

    private static void monde(ServerPlayer dev) {
        FilmWorld.calme(dev, 6000);
        // le joueur du film ne doit pas mourir sous les coups des monstres et des mini-boss
        dev.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 3600, 3, false, false, false));
        dev.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20 * 3600, 0, false, false, false));
        SpawnState state = SpawnState.get(dev.server);
        LOG.info("[film] spawn : phase {}, ancre {}, {}", state.phase(), state.anchor(), state.site());
    }

    private static void spawn(ServerPlayer dev, ServerLevel level, int sens) {
        BlockPos a = SpawnState.get(dev.server).anchor();
        FilmWorld.camera(dev, level, new Vec3(a.getX() + sens * 48, a.getY() + 34, a.getZ() + sens * 56),
                new Vec3(a.getX(), a.getY() + 4, a.getZ()));
    }

    private static BlockPos repere(ServerPlayer dev, String bloc) {
        BlockPos rel = Reperes.bundled().stream().filter(r -> r.bloc().equals(bloc)).map(Reperes.Repere::pos).findFirst()
                .orElseThrow(() -> new IllegalStateException("repère absent : " + bloc));
        return SpawnState.get(dev.server).anchor().offset(rel);
    }

    /** Pose le joueur dans la salle, à quelques pas de l'Aubergiste. */
    private static void taverne(ServerPlayer dev, ServerLevel level) {
        BlockPos musique = repere(dev, "musique_taverne");
        BlockPos aubergiste = repere(dev, "skyzer_beyond:aubergiste");
        BlockPos pieds = null;
        for (int[] d : new int[][] {{-3, -6}, {-2, -5}, {-4, -7}, {0, -6}, {-6, -6}, {-3, -3}, {-3, -9}}) {
            for (int y = 0; y <= 2 && pieds == null; y++) {
                BlockPos p = musique.offset(d[0], y, d[1]);
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
                    pieds = p;
                }
            }
            if (pieds != null) {
                break;
            }
        }
        if (pieds == null) {
            pieds = musique.offset(-3, 0, -6);
        }
        LOG.info("[film] taverne : repère {}, aubergiste {}, joueur {}", musique, aubergiste, pieds);
        FilmWorld.camera(dev, level, Vec3.atBottomCenterOf(pieds), Vec3.atCenterOf(aubergiste.above()));
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Le plateau d'herbe, son liseré, et le barreau des enclos. */
    private static void scene(ServerLevel level) {
        for (int cx = Lot7Plan.X0 >> 4; cx <= Lot7Plan.X1 >> 4; cx++) {
            for (int cz = Lot7Plan.Z0 >> 4; cz <= Lot7Plan.Z1 >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        for (int x = Lot7Plan.X0; x <= Lot7Plan.X1; x++) {
            for (int z = Lot7Plan.Z0; z <= Lot7Plan.Z1; z++) {
                boolean bord = x == Lot7Plan.X0 || x == Lot7Plan.X1 || z == Lot7Plan.Z0 || z == Lot7Plan.Z1;
                set(level, x, Lot7Plan.SOL, z, bord ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK);
                set(level, x, Lot7Plan.SOL - 1, z, Blocks.STONE);
            }
        }
        barriere(level, Lot7Plan.ENCLOS, 8, 6);
    }

    private static void barriere(ServerLevel level, BlockPos c, int rx, int rz) {
        for (int x = -rx; x <= rx; x++) {
            for (int z = -rz; z <= rz; z++) {
                if (Math.abs(x) == rx || Math.abs(z) == rz) {
                    level.setBlockAndUpdate(c.offset(x, 0, z), Blocks.STONE_BRICK_WALL.defaultBlockState());
                }
            }
        }
    }

    private static void portraits(ServerLevel level) {
        BlockPos p = Lot7Plan.PORTRAITS;
        for (int i = 0; i < Lot7Plan.CREATURES.size(); i++) {
            double y = Lot7Plan.CREATURES.get(i).equals("star_moth") || Lot7Plan.CREATURES.get(i).equals("gleaner")
                    ? p.getY() + 0.6 : p.getY();
            Entity e = FilmWorld.poser(level, "skyzer_beyond:" + Lot7Plan.CREATURES.get(i), p.getX() + 5 * i + 0.5, y,
                    p.getZ() + 0.5, 0, false);
            e.setNoGravity(true);
        }
    }

    /** Brouteur, Phalène et Scarabée immobiles devant le joueur, qui a cisailles et fiole. */
    private static void atelier(ServerPlayer dev, ServerLevel level) {
        BlockPos a = Lot7Plan.ATELIER;
        FilmWorld.poser(level, "skyzer_beyond:sap_grazer", a.getX() - 2.5, a.getY(), a.getZ() + 0.5, -30, false);
        FilmWorld.poser(level, "skyzer_beyond:star_moth", a.getX() + 0.5, a.getY() + 1.0, a.getZ() + 0.5, 0, false)
                .setNoGravity(true);
        FilmWorld.poser(level, "skyzer_beyond:brass_beetle", a.getX() + 3.5, a.getY(), a.getZ() + 0.5, 30, false);
        dev.getInventory().clearContent();
        dev.getInventory().setItem(0, new ItemStack(Items.SHEARS));
        dev.getInventory().setItem(1, new ItemStack(Items.GLASS_BOTTLE));
        dev.inventoryMenu.broadcastChanges();
    }

    /** Toute la faune en liberté dans l'enclos. */
    private static void enclos(ServerLevel level) {
        BlockPos c = Lot7Plan.ENCLOS;
        List<String> kinds = List.of("sap_grazer", "sap_grazer", "brass_beetle", "brass_beetle", "star_moth", "star_moth");
        for (int i = 0; i < kinds.size(); i++) {
            FilmWorld.poser(level, "skyzer_beyond:" + kinds.get(i), c.getX() - 5 + 2 * i, c.getY(),
                    c.getZ() - 2 + (i % 3) * 2, 0, true);
        }
    }

    private static void planeur(ServerPlayer dev, ServerLevel level) {
        BlockPos e = Lot7Plan.ENVOL;
        FilmWorld.poser(level, "skyzer_beyond:sky_glider", e.getX() + 0.5, e.getY(), e.getZ() + 0.5, 90, false);
        dev.getInventory().clearContent();
        dev.getInventory().setItem(0, new ItemStack(FaunaContent.SAP_TREAT.get(), 64));
        dev.getInventory().setItem(1, new ItemStack(FaunaContent.GLIDER_HARNESS.get()));
        dev.inventoryMenu.broadcastChanges();
    }

    private static void glaneur(ServerPlayer dev, ServerLevel level) {
        BlockPos g = Lot7Plan.GLANAGE;
        FilmWorld.poser(level, "skyzer_beyond:gleaner", g.getX() + 0.5, g.getY() + 1, g.getZ() + 0.5, 180, true);
        dev.getInventory().clearContent();
        dev.getInventory().setItem(0, new ItemStack(FaunaContent.AWAKENING_CORE.get()));
        dev.inventoryMenu.broadcastChanges();
    }

    private static void lacher(ServerLevel level) {
        BlockPos g = Lot7Plan.GLANAGE;
        ItemStack[] butin = {new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.GOLD_INGOT, 5),
                new ItemStack(Items.APPLE, 4), new ItemStack(SkyzerMaterials.SAP_CRYSTAL.get(), 2),
                new ItemStack(Items.IRON_INGOT, 8)};
        for (int i = 0; i < butin.length; i++) {
            ItemEntity e = new ItemEntity(level, g.getX() - 2.0 + i, g.getY() + 0.5, g.getZ() - 1.0, butin[i], 0, 0, 0);
            e.setDefaultPickUpDelay();
            level.addFreshEntity(e);
        }
    }

    /** Retire les créatures posées sur le plateau (celles déjà montrées). */
    private static void nettoyer(ServerLevel level) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof ServerPlayer) && e.getY() > Lot7Plan.SOL - 2 && e.getX() >= Lot7Plan.X0 - 4
                    && e.getX() <= Lot7Plan.X1 + 4 && e.getZ() >= Lot7Plan.Z0 - 4 && e.getZ() <= Lot7Plan.Z1 + 4) {
                out.add(e);
            }
        }
        out.forEach(Entity::discard);
    }

    private static void ruine(ServerPlayer dev, ServerLevel level, int i) {
        // depuis des points écartés : chaque recherche tombe dans une région neuve
        BlockPos depuis = new BlockPos(-1500 + 900 * (i % 3), 70, -1500 + 900 * (i / 3));
        derniere = FilmWorld.trouver(level, Lot7Plan.RUINES.get(i), depuis);
        if (derniere != null) {
            FilmWorld.survol(dev, level, derniere.getBoundingBox(), 1, 1, 1.0);
        }
    }

    /** Créatures apparues seules avec le terrain : la {@code i}-ème espèce trouvée chargée, loin du plateau. */
    private static void sauvage(ServerPlayer dev, ServerLevel level, int i) {
        if (i == 0) {
            SAUVAGES.clear();
            List<String> vus = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                var key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
                if (key.getNamespace().equals("skyzer_beyond") && Lot7Plan.CREATURES.contains(key.getPath())
                        && e.getY() < Lot7Plan.SOL - 5) {
                    LOG.info("[film] créature sauvage {} en {}", key.getPath(), e.blockPosition());
                    if (!vus.contains(key.getPath())) {
                        vus.add(key.getPath());
                        SAUVAGES.add(e);
                    }
                }
            }
            if (SAUVAGES.isEmpty()) {
                LOG.warn("[film] CONSTAT aucune créature du mod apparue dans les chunks chargés");
            }
        }
        if (i < SAUVAGES.size()) {
            Entity e = SAUVAGES.get(i);
            FilmWorld.camera(dev, level, e.position().add(3.5, 2.0, 3.5), e.getBoundingBox().getCenter());
        }
    }

    /** Monde jetable du film : la moitié est de la géode est retirée pour la voir en coupe. */
    private static void couper(ServerPlayer dev, ServerLevel level, BlockPos p) {
        double x = 0, y = 0, z = 0;
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-10, -10, -10), p.offset(10, 10, 10))) {
            if (level.getBlockState(q).is(SkyzerMaterials.BUDDING_SAP_CRYSTAL.get())) {
                x += q.getX();
                y += q.getY();
                z += q.getZ();
                n++;
            }
        }
        BlockPos centre = BlockPos.containing(x / n, y / n, z / n);
        for (BlockPos q : BlockPos.betweenClosed(centre.offset(1, -9, -11), centre.offset(18, 11, 11))) {
            level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        dev.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 40, 0, false, false, false));
        Vec3 cible = Vec3.atCenterOf(centre);
        FilmWorld.camera(dev, level, cible.add(13, 1, 4), cible);
    }

    private static void geode(ServerPlayer dev, ServerLevel level) {
        BlockPos from = dev.blockPosition();
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow((from.getX() >> 4) + dx, (from.getZ() >> 4) + dz);
                if (chunk == null) {
                    continue;
                }
                var sections = chunk.getSections();
                for (int s = 0; s < sections.length; s++) {
                    if (!sections[s].maybeHas(b -> b.is(SkyzerMaterials.BUDDING_SAP_CRYSTAL.get()))) {
                        continue;
                    }
                    int y0 = level.getSectionYFromSectionIndex(s) << 4;
                    for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), y0,
                            chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), y0 + 15,
                            chunk.getPos().getMaxBlockZ())) {
                        if (level.getBlockState(p).is(SkyzerMaterials.BUDDING_SAP_CRYSTAL.get())) {
                            LOG.info("[film] géode naturelle en {}", p);
                            couper(dev, level, p.immutable());
                            return;
                        }
                    }
                }
            }
        }
        LOG.warn("[film] CONSTAT aucune géode de Sève dans les chunks chargés autour de {}", from);
    }
}
