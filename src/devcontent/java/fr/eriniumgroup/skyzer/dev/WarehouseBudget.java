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
import fr.eriniumgroup.skyzer.warehouse.screen.ScreenBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.screen.WallView;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Temps que prend un très grand Entrepôt côté serveur ({@code -Dskyzer.film=budget}, serveur dédié, S13.3) : 20 Porteurs,
 * 1 000 racks de 200 objets différents, des demandes sans arrêt. On chronomètre ce que font nos modules en fin de tick,
 * d'abord sans Entrepôt, puis au travail : la différence est à lui.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class WarehouseBudget {

    private static final Logger LOG = LogManager.getLogger("skyzer-budget");
    private static final boolean ON = "budget".equals(System.getProperty("skyzer.film"));
    private static final int Y = 100, AISLES = 10, LONG = 17, HIGH = 3, STEP = 4;
    /** Bornes des phases, en ticks. */
    private static final int EMPTY = 400, BUILD = 1000, WARM = 1600, WORK = 5200, BREAK = 5300, END = 5400;

    private static final Random RANDOM = new Random(22);
    private static final List<HubBlockEntity> HUBS = new ArrayList<>();
    private static final List<ItemKey> KINDS = new ArrayList<>();
    private static final List<Long> TIMES = new ArrayList<>();
    private static int ticks, racks, served;
    private static long started;

    private WarehouseBudget() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(TickEvent.ServerTickEvent e) {
        if (ON && e.phase == TickEvent.Phase.END) {
            started = System.nanoTime();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void after(TickEvent.ServerTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) {
            return;
        }
        TIMES.add(System.nanoTime() - started);
        MinecraftServer server = e.getServer();
        ServerLevel l = server.overworld();
        ticks++;
        if (ticks == EMPTY || ticks == WARM) {
            TIMES.clear();
        } else if (ticks == BUILD) {
            report("sans Entrepôt");
            build(l);
            TIMES.clear();
        } else if (ticks == BUILD + 5) {
            report("les premiers ticks après la pose");
        } else if (ticks > BUILD + 40 && ticks < WORK) {
            work(server, l);
        } else if (ticks == WORK) {
            report("au travail");
            screens(server, l);
            LOG.info("[budget] {} racks, {} Porteurs, {} demandes acceptées", racks, WarehouseService.get(server).porters().size(), served);
        } else if (ticks == BREAK) {
            TIMES.clear();
            l.setBlock(new BlockPos(STEP, Y, 9), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        } else if (ticks == BREAK + 3) {
            report("un rail cassé : plan refait");
        } else if (ticks == END) {
            LogManager.shutdown();
            Runtime.getRuntime().halt(0);
        }
    }

    private static void report(String what) {
        long[] t = TIMES.stream().mapToLong(Long::longValue).sorted().toArray();
        LOG.info(String.format(java.util.Locale.ROOT, "[budget] %s : %d ticks, moyenne %.3f ms, milieu %.3f, 99 %% sous %.3f, pire %.3f", what, t.length,
                Arrays.stream(t).average().orElse(0) / 1e6, t[t.length / 2] / 1e6, t[(int) (t.length * .99)] / 1e6, t[t.length - 1] / 1e6));
    }

    /** Huit demandes par seconde, et tout ce qui est livré revient au dépôt. */
    private static void work(MinecraftServer server, ServerLevel l) {
        if (ticks % 20 == 0) {
            for (HubBlockEntity hub : HUBS) {
                for (int i = 0; i < HubBlockEntity.SLOTS; i++) {
                    ItemStack s = hub.output().getStackInSlot(i);
                    if (!s.isEmpty()) {
                        hub.output().setStackInSlot(i, ItemHandlerHelper.insertItem(hub.input(), s, false));
                    }
                }
            }
        }
        if (ticks % 5 < 2) {
            String name = "budget" + RANDOM.nextInt(20);
            var p = FakePlayerFactory.get(l, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
            served += WarehouseService.get(server).ask(p, HUBS.get(RANDOM.nextInt(HUBS.size())), KINDS.get(RANDOM.nextInt(KINDS.size())), 1 + RANDOM.nextInt(300)).count() > 0 ? 1 : 0;
        }
    }

    /** Ce que coûte une vue d'un grand écran mural, calculée quand un joueur est à portée. */
    private static void screens(MinecraftServer server, ServerLevel l) {
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 3; y++) {
                l.setBlock(new BlockPos(x, Y + 6 + y, 0), facing(WarehouseContent.SCREEN.get(), Direction.NORTH), Block.UPDATE_ALL);
            }
        }
        ScreenBlockEntity s = ((ScreenBlockEntity) l.getBlockEntity(new BlockPos(2, Y + 7, 0))).whole();
        WarehouseService service = WarehouseService.get(server);
        for (ScreenBlockEntity.Mode ignored : ScreenBlockEntity.Mode.values()) {
            TIMES.clear();
            for (int i = 0; i < 400; i++) {
                long t = System.nanoTime();
                WallView.of(service, service.net(HUBS.get(0)), s);
                TIMES.add(System.nanoTime() - t);
            }
            report("un écran mural de " + s.width() + " sur " + s.height() + ", vue " + s.mode().id());
            s.next();
        }
    }

    private static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(WarehouseBlock.FACING, d);
    }

    /** Un rail de tête, dix allées de racks des deux côtés, un Garage à chaque bout d'allée. */
    private static void build(ServerLevel l) {
        for (int x = -1; x <= AISLES * STEP + 1; x += 1) {
            for (int z = -2; z <= LONG + 3; z++) {
                l.setChunkForced(x >> 4, z >> 4, true);
                l.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(s -> !s.isEmpty() && s.getMaxStackSize() == 64).limit(200).forEach(s -> KINDS.add(ItemKey.of(s)));
        List<BlockPos> rails = new ArrayList<>();
        for (int x = 0; x <= (AISLES - 1) * STEP; x++) {
            rails.add(new BlockPos(x, Y, 0));
        }
        for (int a = 0; a < AISLES; a++) {
            for (int z = 1; z <= LONG + 1; z++) {
                rails.add(new BlockPos(a * STEP, Y, z));
            }
        }
        BlockState rail = WarehouseContent.RAIL.get().defaultBlockState().setValue(RailBlock.CABLE, true);
        rails.forEach(p -> l.setBlock(p, rail, Block.UPDATE_ALL));
        for (int a = 0; a < AISLES; a++) {
            int x = a * STEP;
            garage(l, new BlockPos(x, Y, -1), Direction.SOUTH);
            garage(l, new BlockPos(x, Y, LONG + 2), Direction.NORTH);
            if (a % 2 == 1) {
                BlockPos at = new BlockPos(x - 2, Y, -1);
                l.setBlock(at, facing(WarehouseContent.HUB.get(), Direction.SOUTH), Block.UPDATE_ALL);
                HUBS.add((HubBlockEntity) l.getBlockEntity(at));
            }
            for (int z = 2; z < LONG + 2 && racks < 1000; z++) {
                for (int y = 0; y < HIGH; y++) {
                    rack(l, new BlockPos(x - 1, Y + y, z), Direction.EAST);
                    rack(l, new BlockPos(x + 1, Y + y, z), Direction.WEST);
                }
            }
        }
        rails.forEach(p -> l.setBlock(p, Block.updateFromNeighbourShapes(l.getBlockState(p), l, p), Block.UPDATE_ALL));
    }

    private static void garage(ServerLevel l, BlockPos at, Direction front) {
        l.setBlock(at, facing(WarehouseContent.GARAGE.get(), front), Block.UPDATE_ALL);
        ((GarageBlockEntity) l.getBlockEntity(at)).setEnergy(1_000_000);
    }

    private static void rack(ServerLevel l, BlockPos at, Direction front) {
        l.setBlock(at, facing(WarehouseContent.rack(RackTier.BASE), front), Block.UPDATE_ALL);
        RackBlockEntity r = (RackBlockEntity) l.getBlockEntity(at);
        for (int slot = 0; slot < 3; slot++) {
            r.handInsert(slot, KINDS.get(RANDOM.nextInt(KINDS.size())), 50 + RANDOM.nextInt(500));
        }
        racks++;
    }
}
