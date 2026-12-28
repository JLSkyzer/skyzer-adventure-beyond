package fr.eriniumgroup.skyzer.dev;

import net.minecraft.util.RandomSource;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import fr.eriniumgroup.skyzer.fusion.FusionCoreBlock;
import fr.eriniumgroup.skyzer.fusion.port.EnergyPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.ManaPortBlockEntity;
import fr.eriniumgroup.skyzer.relic.RelicContent;
import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.schem.PlaceSettings;
import fr.eriniumgroup.skyzer.schem.PlacementTask;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import fr.eriniumgroup.skyzer.schem.SchemPlacer;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import fr.eriniumgroup.skyzer.world.guardian.compass.GuardianResonanceLocator;
import fr.eriniumgroup.skyzer.world.ruin.RuinContent;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelBase;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Préparation côté serveur du film lot6 (M13 et M15), étapes {@code /skzfilm l6_*} de {@link FilmServer}. */
final class Lot6Server {

    private Lot6Server() {}

    static BooleanSupplier step(ServerPlayer dev, String name) {
        ServerLevel level = dev.serverLevel();
        // « l6_ruines0 » : l'indice final désigne la famille
        char fin = name.charAt(name.length() - 1);
        if (Character.isDigit(fin)) {
            int f = fin - '0';
            String famille = Lot6Plan.FAMILLES.get(f);
            return switch (name.substring(0, name.length() - 1)) {
                case "l6_ruines" -> ruins(level, List.of(famille + "/small_1", famille + "/medium_1"),
                        List.of(Lot6Plan.petite(f), Lot6Plan.moyenne(f)));
                case "l6_complexe" -> ruins(level, List.of(famille + "/complex_1"), List.of(Lot6Plan.complexe(f)));
                default -> throw new IllegalArgumentException("étape de film inconnue : " + name);
            };
        }
        return switch (name) {
            case "l6_monde" -> once(() -> world(dev));
            case "l6_materiaux" -> once(() -> materials(level));
            case "l6_porte" -> once(() -> door(dev));
            case "l6_sentinelles" -> once(() -> sentinels(level));
            case "l6_geode" -> once(() -> geode(level));
            case "l6_epee" -> once(() -> sword(dev));
            case "l6_compas" -> once(() -> compass(dev));
            case "l6_fusion" -> once(() -> fusion(level));
            case "l6_mana" -> once(() -> level.setBlockAndUpdate(Lot6Plan.NOYAU.south().above(),
                    FusionContent.MANA_PORT.get().defaultBlockState()));
            case "l6_ingredients" -> once(() -> ingredients(dev));
            case "l6_alimenter" -> once(() -> feed(level));
            case "l6_reliques" -> once(() -> relicWall(level));
            case "l6_nuit" -> once(() -> night(dev));
            case "l6_porter" -> once(() -> equip(dev));
            default -> throw new IllegalArgumentException("étape de film inconnue : " + name);
        };
    }

    private static BooleanSupplier once(Runnable r) {
        return () -> {
            r.run();
            return true;
        };
    }

    private static void effect(ServerPlayer p, MobEffect effect, int amplifier) {
        p.addEffect(new MobEffectInstance(effect, 20 * 900, amplifier, false, false, false));
    }

    private static void world(ServerPlayer dev) {
        MinecraftServer server = dev.server;
        ServerLevel level = dev.serverLevel();
        GameRules rules = level.getGameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        rules.getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
        level.setDayTime(6000);
        level.setWeatherParameters(1_000_000, 0, false, false);
        // le joueur du film ne doit ni mourir sous les coups des Gardiens ni filmer dans le noir
        effect(dev, MobEffects.DAMAGE_RESISTANCE, 4);
        effect(dev, MobEffects.SATURATION, 0);
        effect(dev, MobEffects.NIGHT_VISION, 0);
    }

    private static void set(ServerLevel level, BlockPos pos, Block block) {
        level.setBlockAndUpdate(pos, block.defaultBlockState());
    }

    private static void frame(ServerLevel level, BlockPos pos, ItemStack stack) {
        ItemFrame f = new ItemFrame(level, pos, Direction.NORTH);
        f.setItem(stack, false);
        level.addFreshEntity(f);
    }

    /** Deux gradins de blocs, et les trois objets en cadres sur la face avant du premier. */
    private static void materials(ServerLevel level) {
        BlockPos m = Lot6Plan.MATERIAUX;
        List<Block> front = List.of(SkyzerMaterials.SMALL_SAP_BUD.get(), SkyzerMaterials.MEDIUM_SAP_BUD.get(),
                SkyzerMaterials.LARGE_SAP_BUD.get(), SkyzerMaterials.SAP_CRYSTAL_CLUSTER.get(),
                SkyzerMaterials.SAP_CRYSTAL_BLOCK.get(), SkyzerMaterials.BUDDING_SAP_CRYSTAL.get());
        List<Block> back = List.of(SkyzerMaterials.FUSIONITE_ORE.get(), SkyzerMaterials.RAW_FUSIONITE_BLOCK.get(),
                SkyzerMaterials.FUSIONITE_BLOCK.get());
        for (int i = 0; i < front.size(); i++) {
            BlockPos p = m.offset(i - 3, 0, 0);
            set(level, p, Blocks.POLISHED_BLACKSTONE);
            set(level, p.above(), front.get(i));
        }
        for (int i = 0; i < back.size(); i++) {
            BlockPos p = m.offset(2 * i - 3, 0, 1);
            set(level, p, Blocks.POLISHED_BLACKSTONE);
            set(level, p.above(), Blocks.POLISHED_BLACKSTONE);
            set(level, p.above(2), back.get(i));
        }
        frame(level, m.offset(-2, 0, -1), new ItemStack(SkyzerMaterials.SAP_CRYSTAL.get()));
        frame(level, m.offset(-1, 0, -1), new ItemStack(SkyzerMaterials.RAW_FUSIONITE.get()));
        frame(level, m.offset(0, 0, -1), new ItemStack(SkyzerMaterials.REFINED_FUSIONITE.get()));
    }

    /** Un mur, une porte à Sève de 2 x 3, son socle devant, et un cristal en main. */
    private static void door(ServerPlayer dev) {
        ServerLevel level = dev.serverLevel();
        BlockPos d = Lot6Plan.PORTE;
        for (int x = -3; x <= 4; x++) {
            for (int y = 0; y <= 3; y++) {
                boolean door = (x == 0 || x == 1) && y < 3;
                level.setBlockAndUpdate(d.offset(x, y, 0), door ? RuinContent.SAP_DOOR.get().defaultBlockState()
                        : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
        }
        set(level, d.offset(0, 0, 3), SkyzerMaterials.FUSIONITE_BLOCK.get());
        set(level, d.offset(1, 0, 3), SkyzerMaterials.SAP_CRYSTAL_BLOCK.get());
        set(level, d.offset(0, 1, 3), Blocks.SEA_LANTERN);
        set(level, d.offset(1, 1, 3), Blocks.SEA_LANTERN);
        level.setBlockAndUpdate(Lot6Plan.SOCLE, RuinContent.SAP_SOCKET.get().defaultBlockState());
        dev.getInventory().setItem(1, new ItemStack(SkyzerMaterials.SAP_CRYSTAL.get()));
        dev.inventoryMenu.broadcastChanges();
    }

    private static void sentinels(ServerLevel level) {
        List<String> kinds = List.of("warden", "sapcaster", "drone", "colossus");
        int[] dx = {-7, -3, 1, 7};
        for (int i = 0; i < kinds.size(); i++) {
            SentinelBase s = SentinelEntities.byKind(kinds.get(i)).create(level);
            BlockPos pos = Lot6Plan.SENTINELLES.offset(dx[i], i == 2 ? 1 : 0, 0);
            s.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
            s.setYHeadRot(180);
            s.setYBodyRot(180);
            s.setHome(pos);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.COMMAND, null, null);
            level.addFreshEntity(s);
        }
    }

    private static void geode(ServerLevel level) {
        ConfiguredFeature<?, ?> geode = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE,
                        new ResourceLocation("skyzer_beyond", "sap_geode")));
        // La géode refuse de naître dans l'air : pierre autour, pose, puis la pierre restante est retirée.
        BlockPos from = Lot6Plan.GEODE.offset(-4, -4, -4), to = Lot6Plan.GEODE.offset(14, 14, 14);
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (!geode.place(level, level.getChunkSource().getGenerator(), RandomSource.create(42L), Lot6Plan.GEODE)) {
            throw new IllegalStateException("géode refusée : sapGeodes.generate est-il à true ?");
        }
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            if (level.getBlockState(p).is(Blocks.STONE)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Pose plusieurs .schem du mod par le lecteur maison ; vrai quand tout est posé. */
    private static BooleanSupplier ruins(ServerLevel level, List<String> noms, List<BlockPos> ancres) {
        List<PlacementTask> taches = new ArrayList<>();
        return () -> {
            if (taches.isEmpty()) {
                for (int i = 0; i < noms.size(); i++) {
                    String nom = "ruins/" + noms.get(i);
                    taches.add(SchemPlacer.place(level, SchemLibrary.get(nom)
                            .orElseThrow(() -> new IllegalStateException(".schem introuvable : " + nom)),
                            ancres.get(i), PlaceSettings.DEFAULT));
                }
            }
            return taches.stream().allMatch(PlacementTask::done);
        };
    }

    /** Une lame assez affûtée pour qu'un combat filmé tienne en quelques secondes. */
    private static void sword(ServerPlayer dev) {
        ItemStack lame = new ItemStack(Items.NETHERITE_SWORD);
        lame.enchant(Enchantments.SHARPNESS, 80);
        lame.setHoverName(Component.literal("Lame du film"));
        dev.getInventory().clearContent();
        dev.getInventory().setItem(0, lame);
        dev.inventoryMenu.broadcastChanges();
    }

    /**
     * Le monde plat ne génère aucune structure : la recherche vanilla de la Boussole est remplacée par les arènes que
     * le film a posées. Le reste (filtre, distance arrondie, aiguille) est le code du mod.
     */
    private static void compass(ServerPlayer dev) {
        GuardianResonanceLocator.structureLocatorForTest((level, tag, from, radius) -> {
            BlockPos best = null;
            for (int f = 0; f < Lot6Plan.FAMILLES.size(); f++) {
                String path = tag.location().getPath();
                BlockPos at = Lot6Plan.complexe(f);
                if ((path.equals("guardian_complexes") || path.endsWith("/" + Lot6Plan.FAMILLES.get(f)))
                        && (best == null || at.distSqr(from) < best.distSqr(from))) {
                    best = at;
                }
            }
            return best;
        });
        dev.getInventory().setItem(1, new ItemStack(CodexContent.RESONANCE_COMPASS.get()));
        dev.inventoryMenu.broadcastChanges();
    }

    /** Le cube sans son port de mana : noyau au nord, port d'énergie à l'ouest, arbre à l'est, moteur créatif. */
    private static void fusion(ServerLevel level) {
        fusion(level, Lot6Plan.NOYAU);
    }

    /** Le multibloc complet et son moteur, derrière ce noyau tourné vers le nord. */
    static void fusion(ServerLevel level, BlockPos core) {
        BlockPos center = core.south();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    int axes = Math.abs(x) + Math.abs(y) + Math.abs(z);
                    if (axes < 2) {
                        continue;
                    }
                    set(level, center.offset(x, y, z),
                            y == -1 || axes == 3 ? FusionContent.CASING.get() : FusionContent.FRAME.get());
                }
            }
        }
        set(level, center.below(), FusionContent.ITEM_PORT.get());
        set(level, center.south(), FusionContent.ITEM_PORT.get());
        set(level, center.west(), FusionContent.ENERGY_PORT.get());
        level.setBlockAndUpdate(center.east(), FusionContent.KINETIC_PORT.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        BlockState motor = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("create", "creative_motor"))
                .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST);
        level.setBlockAndUpdate(center.east(2), motor);
        level.setBlockAndUpdate(core, FusionContent.CORE.get().defaultBlockState()
                .setValue(FusionCoreBlock.FACING, Direction.NORTH));
    }

    private static ItemStack stack(String id, int count) {
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (item == null || item == Items.AIR) {
            throw new IllegalStateException("objet inconnu : " + id);
        }
        return new ItemStack(item, count);
    }

    private static void ingredients(ServerPlayer dev) {
        dev.getInventory().clearContent();
        dev.getInventory().setItem(0, stack("skyzer_beyond:refined_fusionite", 2));
        dev.getInventory().setItem(1, stack("botania:manasteel_ingot", 1));
        dev.getInventory().setItem(2, stack("create:brass_ingot", 1));
        dev.inventoryMenu.broadcastChanges();
    }

    /** Remplit les ports de mana et d'énergie et monte le moteur créatif à 64 tours/minute. */
    private static void feed(ServerLevel level) {
        BlockPos center = Lot6Plan.NOYAU.south();
        if (!(level.getBlockEntity(center.above()) instanceof ManaPortBlockEntity mana)
                || !(level.getBlockEntity(center.west()) instanceof EnergyPortBlockEntity energy)) {
            throw new IllegalStateException("ports de Fusion absents");
        }
        mana.receiveMana(100_000);
        for (int i = 0; i < 10; i++) {
            energy.receiveEnergy(100_000, false);
        }
        ScrollValueBehaviour vitesse = BlockEntityBehaviour.get(level, center.east(2), ScrollValueBehaviour.TYPE);
        if (vitesse == null) {
            throw new IllegalStateException("moteur créatif sans réglage de vitesse");
        }
        vitesse.setValue(64);
    }

    /** Les onze reliques, en cadres sur deux rangs. */
    private static void relicWall(ServerLevel level) {
        BlockPos r = Lot6Plan.RELIQUES;
        for (int x = -4; x <= 3; x++) {
            for (int y = 0; y <= 3; y++) {
                set(level, r.offset(x, y, 0), Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        RelicType[] types = RelicType.values();
        for (int i = 0; i < types.length; i++) {
            int rang = i < 6 ? 0 : 1;
            frame(level, r.offset(2 - (i - 6 * rang), 2 - rang, -1), new ItemStack(RelicContent.item(types[i])));
        }
    }

    private static void night(ServerPlayer dev) {
        dev.removeEffect(MobEffects.NIGHT_VISION);
        dev.serverLevel().setDayTime(18000);
        dev.getInventory().clearContent();
        dev.inventoryMenu.broadcastChanges();
    }

    private static void equip(ServerPlayer dev) {
        List<RelicType> portees = List.of(RelicType.SEVE_LENS, RelicType.FUSION_RING, RelicType.SAP_TALISMAN);
        var curios = CuriosApi.getCuriosInventory(dev).resolve()
                .orElseThrow(() -> new IllegalStateException("pas d'inventaire Curios"));
        for (int i = 0; i < portees.size(); i++) {
            curios.setEquippedCurio("relic", i, new ItemStack(RelicContent.item(portees.get(i))));
        }
    }
}
