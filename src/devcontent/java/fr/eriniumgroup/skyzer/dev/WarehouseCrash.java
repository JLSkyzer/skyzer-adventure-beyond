package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Arrêt brutal réel d'un Entrepôt au travail ({@code -Dskyzer.film=arret}, serveur dédié) : chaque lancement recompte tout,
 * fait travailler le robot en écrivant chunks et {@code SavedData} chacun de son côté, puis tue le programme sans prévenir
 * ({@code halt}). Le compte doit être exact au lancement suivant. L'Entrepôt couvre trois chunks : racks, Hub, racks.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class WarehouseCrash {

    private static final Logger LOG = LogManager.getLogger("skyzer-arret");
    private static final boolean ON = "arret".equals(System.getProperty("skyzer.film"));
    private static final BlockPos BASE = new BlockPos(8, 0, 4);
    private static final int LENGTH = 30, HUB_X = 14, Y = 100;
    private static final ItemKey IRON = ItemKey.of(new ItemStack(Items.IRON_INGOT)), GOLD = ItemKey.of(new ItemStack(Items.GOLD_INGOT));
    private static final long IRONS = 6000, GOLDS = 1500;

    private static final Random RANDOM = new Random();
    private static int ticks, end;
    private static int chunkSaves, dataSaves;

    private WarehouseCrash() {}

    private static BlockPos at(int x, int y, int z) {
        return BASE.offset(x, Y + y, z);
    }

    private static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(WarehouseBlock.FACING, d);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = e.getServer();
        ServerLevel l = server.overworld();
        ticks++;
        if (ticks == 20) {
            for (int c = BASE.getX() >> 4; c <= BASE.getX() + LENGTH + 1 >> 4; c++) {
                l.setChunkForced(c, BASE.getZ() >> 4, true);
            }
        } else if (ticks == 60 && !(l.getBlockEntity(at(0, 0, 0)) instanceof GarageBlockEntity)) {
            build(l);
            server.saveEverything(true, true, true);
            LOG.info("[arret] Entrepôt posé et sauvegardé");
        } else if (ticks == 200) {
            long iron = count(l, IRON), gold = count(l, GOLD);
            LOG.info("[arret] compte : fer {} sur {}, or {} sur {} : {}", iron, IRONS, gold, GOLDS, iron == IRONS && gold == GOLDS ? "EXACT" : "ÉCART");
            end = ticks + 600 + RANDOM.nextInt(2000);
        } else if (ticks > 200) {
            work(server, l);
        }
    }

    private static void work(MinecraftServer server, ServerLevel l) {
        HubBlockEntity hub = (HubBlockEntity) l.getBlockEntity(at(HUB_X, 0, 1));
        if (ticks % 40 == 0) {
            // le joueur remet au dépôt ce qu'il a reçu, et redemande
            for (int i = 0; i < HubBlockEntity.SLOTS; i++) {
                ItemStack s = hub.output().getStackInSlot(i);
                if (!s.isEmpty()) {
                    hub.output().setStackInSlot(i, ItemHandlerHelper.insertItem(hub.input(), s, false));
                }
            }
            if (RANDOM.nextInt(3) == 0) {
                WarehouseService.get(server).ask(FakePlayerFactory.getMinecraft(l), hub, RANDOM.nextBoolean() ? IRON : GOLD, 1 + RANDOM.nextInt(900));
            }
        }
        if (RANDOM.nextInt(90) == 0) {
            saveOneChunk(l);
        }
        if (RANDOM.nextInt(140) == 0) {
            server.overworld().getDataStorage().save();
            dataSaves++;
        }
        if (ticks >= end) {
            boolean busy = WarehouseService.get(server).porters().stream().anyMatch(p -> !p.cargo.isEmpty());
            LOG.info("[arret] coupure au tick {} : robot {}, {} chunks et {} données écrits à part, compte {} et {}", ticks, busy ? "chargé" : "vide", chunkSaves, dataSaves, count(l, IRON), count(l, GOLD));
            LogManager.shutdown();
            Runtime.getRuntime().halt(137);
        }
    }

    /** Écrit un seul des trois chunks : les autres gardent leur retard. */
    private static void saveOneChunk(ServerLevel l) {
        List<LevelChunk> late = new ArrayList<>();
        int keep = (BASE.getX() >> 4) + RANDOM.nextInt(3);
        for (int c = BASE.getX() >> 4; c <= BASE.getX() + LENGTH + 1 >> 4; c++) {
            LevelChunk k = l.getChunk(c, BASE.getZ() >> 4);
            if (c != keep && k.isUnsaved()) {
                k.setUnsaved(false);
                late.add(k);
            }
        }
        l.getChunkSource().save(false);
        late.forEach(k -> k.setUnsaved(true));
        chunkSaves++;
    }

    private static long in(ItemStackHandler h, ItemKey key) {
        long n = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            n += key.matches(h.getStackInSlot(i)) ? h.getStackInSlot(i).getCount() : 0;
        }
        return n;
    }

    private static long count(ServerLevel l, ItemKey key) {
        long n = 0;
        for (BlockPos p : BlockPos.betweenClosed(at(0, 0, -1), at(LENGTH, 3, 1))) {
            if (l.getBlockEntity(p) instanceof RackBlockEntity r) {
                n += r.storage().count(key);
            } else if (l.getBlockEntity(p) instanceof HubBlockEntity h) {
                n += in(h.input(), key) + in(h.output(), key);
            } else if (l.getBlockEntity(p) instanceof GarageBlockEntity g) {
                n += g.carried().getOrDefault(key, 0L);
            }
        }
        for (var p : WarehouseService.get(l.getServer()).porters()) {
            n += p.cargo.getOrDefault(key, 0L);
        }
        for (ItemEntity i : l.getEntitiesOfClass(ItemEntity.class, new AABB(at(-4, -4, -6), at(LENGTH + 4, 8, 8)))) {
            n += key.matches(i.getItem()) ? i.getItem().getCount() : 0;
        }
        return n;
    }

    private static void build(ServerLevel l) {
        for (int x = -1; x <= LENGTH + 1; x++) {
            for (int z = -3; z <= 3; z++) {
                l.setBlock(at(x, -1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockState rail = WarehouseContent.RAIL.get().defaultBlockState().setValue(RailBlock.CABLE, true);
        l.setBlock(at(0, 0, 0), facing(WarehouseContent.GARAGE.get(), Direction.EAST), Block.UPDATE_ALL);
        for (int x = 1; x <= LENGTH; x++) {
            l.setBlock(at(x, 0, 0), rail, Block.UPDATE_ALL);
        }
        l.setBlock(at(HUB_X, 0, 1), facing(WarehouseContent.HUB.get(), Direction.NORTH), Block.UPDATE_ALL);
        for (int x : new int[] {2, 3, LENGTH - 2, LENGTH - 1}) {
            for (int y = 0; y < 3; y++) {
                l.setBlock(at(x, y, -1), facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH), Block.UPDATE_ALL);
            }
        }
        for (BlockPos q : BlockPos.betweenClosed(at(1, 0, 0), at(LENGTH, 0, 0))) {
            l.setBlock(q, Block.updateFromNeighbourShapes(l.getBlockState(q), l, q), Block.UPDATE_ALL);
        }
        ((GarageBlockEntity) l.getBlockEntity(at(0, 0, 0))).setEnergy(1_000_000);
        long iron = IRONS, gold = GOLDS;
        for (int x : new int[] {2, LENGTH - 2, 3, LENGTH - 1}) {
            for (int y = 0; y < 3 && iron + gold > 0; y++) {
                RackBlockEntity r = (RackBlockEntity) l.getBlockEntity(at(x, y, -1));
                iron -= r.handInsert(0, IRON, Math.min(iron, 1200));
                gold -= r.handInsert(1, GOLD, Math.min(gold, 400));
            }
        }
        if (iron + gold > 0) {
            throw new IllegalStateException("stock de départ incomplet : " + iron + " fer, " + gold + " or");
        }
    }
}
