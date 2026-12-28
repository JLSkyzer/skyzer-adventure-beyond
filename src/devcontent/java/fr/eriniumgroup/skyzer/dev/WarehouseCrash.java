package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.FluidUtil;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.WorkBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.journal.OpId;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import fr.eriniumgroup.skyzer.warehouse.remote.ChipItem;
import fr.eriniumgroup.skyzer.warehouse.remote.Link;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.TankBlockEntity;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Arrêt brutal réel d'un Entrepôt au travail ({@code -Dskyzer.film=arret}, serveur dédié) : chaque lancement recompte tout,
 * fait travailler le robot en écrivant chunks et {@code SavedData} chacun de son côté, puis tue le programme sans prévenir
 * ({@code halt}). Deux Stations font et défont des blocs de fer, un Coupleur fond du minerai, un Terminal distant posé dans le Nether reçoit et renvoie,
 * de l'eau tourne entre deux Cuves et un réservoir. Le compte doit être exact au lancement suivant. L'Entrepôt couvre trois chunks : racks, Hub, racks.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class WarehouseCrash {

    private static final Logger LOG = LogManager.getLogger("skyzer-arret");
    private static final String FILM = System.getProperty("skyzer.film", "");
    /** {@code arret-eau} : aucune commande ni demande, le Porteur a donc le temps de porter l'eau, et la coupure l'attend ;
     * {@code arret-plein} : coupe aussitôt, avec un Importeur plein à qui la reprise doit encore rendre une pile. */
    private static final boolean FULL = "arret-plein".equals(FILM), ALL_STEPS = "arret-etapes".equals(FILM), WET = "arret-eau".equals(FILM), ON = FULL || ALL_STEPS || WET || "arret".equals(FILM);
    private static final BlockPos BASE = new BlockPos(8, 0, 4);
    private static final int LENGTH = 30, HUB_X = 14, Y = 100;
    /** Exporteur et Importeur, chacun dans un chunk, avec un coffre dans le dos. */
    private static final int OUT_X = 5, IN_X = 26;
    /** Deux Stations, un Coupleur et son haut fourneau, le Terminal de dépôt. */
    private static final int PACK_X = 18, UNPACK_X = 25, MELT_X = 20, DONE_X = 22, DESK_X = 16;
    private static final ItemKey IRON = ItemKey.of(new ItemStack(Items.IRON_INGOT)), GOLD = ItemKey.of(new ItemStack(Items.GOLD_INGOT)),
            BLOCK = ItemKey.of(new ItemStack(Items.IRON_BLOCK)), RAW = ItemKey.of(new ItemStack(Items.RAW_IRON)), COAL = ItemKey.of(new ItemStack(Items.COAL)),
            NUGGET = ItemKey.of(new ItemStack(Items.IRON_NUGGET)), CHAIN = ItemKey.of(new ItemStack(Items.CHAIN));
    /**
     * L'Exporteur remplit un réservoir, l'Importeur en vide un autre, l'essai porte l'eau du premier au second : un seul
     * réservoir serait une boucle, que l'Exporteur refuse. Tout est dans le même chunk, donc écrit au même instant.
     */
    private static final int POUR_X = 8, POOL_X = 9, DRAW_X = 10;
    private static final long WATERS = 20_000;
    private static final long IRONS = 6000, GOLDS = 1500, RAWS = 500;

    private static final Random RANDOM = new Random();
    /** Un lancement sur deux ne fait que des demandes à étapes : au milieu des autres commandes, elles n'auraient pas le temps. */
    private static final boolean STEPS = ALL_STEPS || RANDOM.nextBoolean();
    private static int ticks, end;
    private static int chunkSaves, dataSaves, wishes;
    private static long flown, wasAboard, seen;
    private static String last = "";
    /** Commandes retrouvées au lancement ({@code arret-etapes}) : rien d'autre n'est demandé tant qu'elles ne sont pas finies. */
    private static java.util.Set<java.util.UUID> resumed;
    /**
     * L'essai porte des piles d'un coffre à l'autre, sur deux chunks que Minecraft n'écrit pas au même instant : comme pour
     * un joueur, une coupure entre les deux écritures double ou perd ces piles. Cet écart-là se calcule, et s'ajoute à
     * l'attendu du lancement suivant : tout autre écart vient de l'Entrepôt. Fer puis or : porté, connu du chunk de départ,
     * connu du chunk d'arrivée.
     */
    private static final long[] CARRIED = new long[2], FROM_SAVED = new long[2], TO_SAVED = new long[2];
    private static final Path EXPECTED = Path.of("arret-attendu.txt");

    private WarehouseCrash() {}

    private static BlockPos at(int x, int y, int z) {
        return BASE.offset(x, Y + y, z);
    }

    private static RemoteBlockEntity remote(ServerLevel l) {
        return (RemoteBlockEntity) l.getServer().getLevel(Level.NETHER).getBlockEntity(at(0, 0, 0));
    }

    private static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(WarehouseBlock.FACING, d);
    }

    @SubscribeEvent
    public static void onChunkSave(ChunkDataEvent.Save e) {
        if (ON && e.getLevel() instanceof ServerLevel l && l.dimension() == Level.OVERWORLD) {
            for (int x : new int[] {OUT_X, IN_X}) {
                if (e.getChunk().getPos().equals(new ChunkPos(at(x, 0, 2)))) {
                    System.arraycopy(CARRIED, 0, x == OUT_X ? FROM_SAVED : TO_SAVED, 0, 2);
                }
            }
        }
    }

    private static long[] expected() {
        try {
            return Files.exists(EXPECTED) ? Arrays.stream(Files.readString(EXPECTED).trim().split(" ")).mapToLong(Long::parseLong).toArray() : new long[] {IRONS + RAWS, GOLDS};
        } catch (IOException x) {
            throw new UncheckedIOException(x);
        }
    }

    private static void expect(long iron, long gold) {
        try {
            Files.writeString(EXPECTED, iron + " " + gold);
        } catch (IOException x) {
            throw new UncheckedIOException(x);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = e.getServer();
        ServerLevel l = server.overworld();
        ticks++;
        if (WET) {
            watch(l);
        }
        if (ticks == 20) {
            for (int c = BASE.getX() >> 4; c <= BASE.getX() + LENGTH + 1 >> 4; c++) {
                l.setChunkForced(c, BASE.getZ() >> 4, true);
            }
            server.getLevel(Level.NETHER).setChunkForced(BASE.getX() >> 4, BASE.getZ() >> 4, true);
        } else if (ticks == 60 && !(l.getBlockEntity(at(0, 0, 0)) instanceof GarageBlockEntity)) {
            build(l);
            expect(IRONS + RAWS, GOLDS);
            server.saveEverything(true, true, true);
            LOG.info("[arret] Entrepôt posé et sauvegardé");
        } else if (ticks == 200) {
            long iron = irons(l), gold = count(l, GOLD), water = count(l, water());
            long[] due = expected();
            LOG.info("[arret] compte : fer {} sur {}, or {} sur {}, eau {} sur {} : {}", iron, due[0], gold, due[1], water, WATERS, iron == due[0] && gold == due[1] && water == WATERS ? "EXACT" : "ÉCART");
            LOG.info("[arret] où : fer {} ; blocs {} ; brut {} ; or {} ; eau {}", where(l, IRON), where(l, BLOCK), where(l, RAW), where(l, GOLD), where(l, water()));
            end = ticks + (FULL ? 20 : ALL_STEPS ? 9000 : 600 + RANDOM.nextInt(2000));
        } else if (ticks > 200) {
            work(server, l);
        }
    }

    /** Écrit le détail de l'eau dès que son total change : l'instant et le bloc de la perte. */
    private static void watch(ServerLevel l) {
        if (!l.isLoaded(at(0, 0, 0)) || !(l.getBlockEntity(at(DRAW_X, 0, 2)) instanceof net.minecraft.world.level.block.entity.BlockEntity) || remote(l) == null) {
            return;
        }
        long n = count(l, water());
        String now = where(l, water()) + ", réservoirs " + pool(l);
        if (n != seen) {
            LOG.info("[arret] eau : {} puis {} au tick {} ; avant : {} ; après : {}", seen, n, ticks, last, now);
        }
        seen = n;
        last = now;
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
            OutputBlockEntity done = (OutputBlockEntity) l.getBlockEntity(at(DONE_X, 0, 1));
            for (int i = 0; i < OutputBlockEntity.SLOTS; i++) {
                done.bin().setStackInSlot(i, ItemHandlerHelper.insertItem(hub.input(), done.bin().getStackInSlot(i), false));
            }
            if (!WET) {
                craft(server, l, hub);
                travel(server, l);
            }
            // l'essai porte à l'Importeur ce que l'Exporteur a livré : la matière tourne sans fin
            FluidUtil.tryFluidTransfer(tank(l, DRAW_X, 2), tank(l, POOL_X, 1), Integer.MAX_VALUE, true);
            ChestBlockEntity from = (ChestBlockEntity) l.getBlockEntity(at(OUT_X, 0, 2)), to = (ChestBlockEntity) l.getBlockEntity(at(IN_X, 0, 2));
            for (int i = 0; i < 27; i++) {
                if (to.getItem(i).isEmpty() && RANDOM.nextInt(3) == 0) {
                    ItemStack s = from.removeItemNoUpdate(i);
                    CARRIED[0] += IRON.matches(s) ? s.getCount() : 0;
                    CARRIED[1] += GOLD.matches(s) ? s.getCount() : 0;
                    to.setItem(i, s);
                    from.setChanged();
                }
            }
            if (!WET && RANDOM.nextInt(3) == 0) {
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
        if (ticks >= end && FULL) {
            PortBlockEntity in = (PortBlockEntity) l.getBlockEntity(at(IN_X, 0, 1));
            long iron = irons(l), gold = count(l, GOLD);
            for (int i = 0; i < PortBlockEntity.SLOTS; i++) {
                in.buffer().setStackInSlot(i, (i < 4 ? GOLD : IRON).stack(64));
            }
            in.log().add(new Op<>(new OpId(77, 5), in.storeId(), IRON, -64));
            in.setChanged();
            expect(irons(l) + 64, count(l, GOLD));
            server.saveEverything(true, true, true);
            LOG.info("[arret] coupure, Importeur plein : fer {} puis {}, or {} puis {}", iron, irons(l), gold, count(l, GOLD));
            LogManager.shutdown();
            Runtime.getRuntime().halt(137);
        }
        long aboard = WarehouseService.get(server).porters().stream().mapToLong(p -> p.cargo.getOrDefault(water(), 0L)).sum();
        flown += Math.max(0, aboard - wasAboard);
        wasAboard = aboard;
        if (ticks >= end && (!WET || aboard > 0 || ticks > end + 2400)) {
            boolean busy = WarehouseService.get(server).porters().stream().anyMatch(p -> !p.cargo.isEmpty());
            LOG.info("[arret] eau à bord : {}, dans les réservoirs : {}, chargée depuis le lancement : {}", aboard, pool(l), flown);
            LOG.info("[arret] coupure au tick {} : robot {}, {} chunks et {} données écrits à part, compte {} et {}", ticks, busy ? "chargé" : "vide", chunkSaves, dataSaves, irons(l), count(l, GOLD));
            long[] due = expected();
            long iron = TO_SAVED[0] - FROM_SAVED[0], gold = TO_SAVED[1] - FROM_SAVED[1];
            expect(due[0] + iron, due[1] + gold);
            WarehouseService s = WarehouseService.get(server);
            LOG.info("[arret] demandes à deux étapes : {} ({}), chaînes : {}, pépites : {}, en cours : {}", wishes, STEPS ? "oui" : "non", count(l, CHAIN), count(l, NUGGET),
                    s.orders(s.net((HubBlockEntity) l.getBlockEntity(at(HUB_X, 0, 1)))).stream().map(o -> o.card.result().key().token() + " " + o.made + "/" + o.wanted() + " " + o.cause).toList());
            LOG.info("[arret] entre deux coffres : {} fer et {} or portés, écart attendu {} et {}", CARRIED[0], CARRIED[1], iron, gold);
            LogManager.shutdown();
            Runtime.getRuntime().halt(137);
        }
    }

    /** Ce qui est arrivé dans le Nether repart, et le Terminal distant redemande. */
    private static void travel(MinecraftServer server, ServerLevel l) {
        RemoteBlockEntity r = remote(l);
        r.setEnergy(RemoteBlockEntity.CAPACITY);
        for (int i = 0; i < RemoteBlockEntity.SLOTS; i++) {
            r.out().setStackInSlot(i, ItemHandlerHelper.insertItem(r.in(), r.out().getStackInSlot(i), false));
        }
        Link link = WarehouseService.get(server).links().of(r.chip().getStackInSlot(0));
        if (link != null && RANDOM.nextInt(3) == 0) {
            WarehouseService.get(server).links().fetch(FakePlayerFactory.getMinecraft(l), r, link, RANDOM.nextBoolean() ? IRON : GOLD, 1 + RANDOM.nextInt(400));
        }
    }

    /** Commandes sans fin, dont certaines sont annulées en route. */
    private static void craft(MinecraftServer server, ServerLevel l, HubBlockEntity hub) {
        WarehouseService s = WarehouseService.get(server);
        var net = s.net(hub);
        if (net == null) {
            return;
        }
        var orders = s.orders(net);
        if (ALL_STEPS && resumed == null) {
            resumed = new java.util.HashSet<>(orders.stream().map(o -> o.id).toList());
            LOG.info("[arret] commandes reprises : {}", orders.stream().map(o -> o.card.result().key().token() + " " + o.made + "/" + o.wanted()).toList());
        }
        if (ALL_STEPS && !resumed.isEmpty()) {
            if (orders.stream().noneMatch(o -> resumed.contains(o.id))) {
                LOG.info("[arret] reprises toutes finies en {} s, chaînes : {}", (ticks - 200) / 20, count(l, CHAIN));
                resumed.clear();
                end = ticks + 600 + RANDOM.nextInt(2000);
            }
            return;
        }
        if (ALL_STEPS && end - ticks > 2600) {
            end = ticks + 600 + RANDOM.nextInt(2000);
        }
        if (!orders.isEmpty() && RANDOM.nextInt(25) == 0) {
            s.cancelOrder(net, orders.get(RANDOM.nextInt(orders.size())).id);
        }
        if (STEPS) { // des pépites, puis des chaînes : l'Entrepôt trouve seul les deux étapes
            if (orders.size() < 3) {
                s.make(FakePlayerFactory.getMinecraft(l), hub, CHAIN, 1 + RANDOM.nextInt(20)).thenAccept(a -> wishes += a.count() > 0 ? 1 : 0);
            }
            return;
        }
        if (orders.size() < 5) {
            Card<ItemKey> card = switch (RANDOM.nextInt(3)) {
                case 0 -> Cards.table(l, Collections.nCopies(9, IRON));
                case 1 -> Cards.table(l, Arrays.asList(BLOCK, null, null, null, null, null, null, null, null));
                default -> new Card<>("minecraft:blast_furnace", List.of(new Card.Part<>(RAW, 1)), List.of(new Card.Part<>(IRON, 1)));
            };
            s.order(FakePlayerFactory.getMinecraft(l), hub, card, 1 + RANDOM.nextInt(120));
        }
    }

    /** Tout le fer, sous ses trois formes : fondre et assembler n'en changent pas le total. */
    private static long irons(ServerLevel l) {
        // en neuvièmes de lingot : une chaîne vaut un lingot et deux pépites
        long n = 9 * (count(l, IRON) + 9 * count(l, BLOCK) + count(l, RAW)) + count(l, NUGGET) + 11 * count(l, CHAIN);
        return n % 9 == 0 ? n / 9 : -n;
    }

    /** Écrit un seul des trois chunks : les autres gardent leur retard. */
    private static void saveOneChunk(ServerLevel l) {
        if (RANDOM.nextInt(3) == 0) {
            l.getServer().getLevel(Level.NETHER).getChunkSource().save(false);
            chunkSaves++;
            return;
        }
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

    /** Fluides compris : un port les garde à part de ses cases. */
    private static long in(ItemStackHandler h, ItemKey key) {
        return Bins.count(h, key);
    }

    /** Pas une constante : la goutte n'existe pas encore quand cette classe se charge. */
    private static ItemKey water() {
        return DropItem.key(new FluidStack(Fluids.WATER, 1));
    }

    private static IFluidHandler tank(ServerLevel l, int x, int z) {
        return l.getBlockEntity(at(x, 0, z)).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(() -> new IllegalStateException("pas de réservoir en " + x));
    }

    private static long pool(ServerLevel l) {
        return tank(l, POOL_X, 1).getFluidInTank(0).getAmount() + tank(l, DRAW_X, 2).getFluidInTank(0).getAmount();
    }

    private static long count(ServerLevel l, ItemKey key) {
        long n = 0;
        for (BlockPos p : BlockPos.betweenClosed(at(0, 0, -1), at(LENGTH, 3, 2))) {
            n += l.getBlockEntity(p) instanceof WarehouseBlockEntity b ? b.kept().getOrDefault(key, 0L) - b.owed(key) : 0;
            if (l.getBlockEntity(p) instanceof RackBlockEntity r) {
                n += r.storage().count(key);
            } else if (l.getBlockEntity(p) instanceof TankBlockEntity t) {
                n += t.shelf().count(key);
            } else if (l.getBlockEntity(p) instanceof RegistrarBlockEntity d) {
                n += d.content().getOrDefault(key, 0L);
            } else if (l.getBlockEntity(p) instanceof HubBlockEntity h) {
                n += in(h.input(), key) + in(h.output(), key);
            } else if (l.getBlockEntity(p) instanceof PortBlockEntity b) {
                n += in(b.buffer(), key);
            } else if (l.getBlockEntity(p) instanceof WorkBlockEntity w) {
                n += w.inside(key);
            } else if (l.getBlockEntity(p) instanceof OutputBlockEntity o) {
                n += in(o.bin(), key);
            } else if (l.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity f) {
                n += f.countItem(key.item());
            } else if (l.getBlockEntity(p) instanceof ChestBlockEntity c) {
                n += c.countItem(key.item());
            } else if (l.getBlockEntity(p) instanceof GarageBlockEntity g) {
                n += g.carried().getOrDefault(key, 0L);
            }
        }
        n += key.equals(water()) ? pool(l) : 0;
        RemoteBlockEntity far = remote(l);
        n += in(far.in(), key) + in(far.out(), key) + far.kept().getOrDefault(key, 0L) - far.owed(key);
        for (var p : WarehouseService.get(l.getServer()).porters()) {
            n += p.cargo.getOrDefault(key, 0L);
        }
        for (ItemEntity i : l.getEntitiesOfClass(ItemEntity.class, new AABB(at(-4, -4, -6), at(LENGTH + 4, 8, 8)))) {
            n += key.matches(i.getItem()) ? i.getItem().getCount() : 0;
        }
        return n;
    }

    /** Le détail du compte, bloc par bloc : dit où regarder en cas d'écart. */
    private static String where(ServerLevel l, ItemKey key) {
        StringBuilder t = new StringBuilder("Nether " + in(remote(l).in(), key) + " + " + in(remote(l).out(), key) + " dû " + remote(l).owed(key) + ", ");
        for (BlockPos p : BlockPos.betweenClosed(at(0, 0, -1), at(LENGTH, 3, 2))) {
            long n = l.getBlockEntity(p) instanceof RackBlockEntity r ? r.storage().count(key) : l.getBlockEntity(p) instanceof TankBlockEntity tank ? tank.shelf().count(key) : l.getBlockEntity(p) instanceof HubBlockEntity h ? in(h.input(), key) + in(h.output(), key)
                    : l.getBlockEntity(p) instanceof PortBlockEntity b ? in(b.buffer(), key) : l.getBlockEntity(p) instanceof ChestBlockEntity c ? c.countItem(key.item())
                    : l.getBlockEntity(p) instanceof RegistrarBlockEntity d ? d.content().getOrDefault(key, 0L) : 0;
            long due = l.getBlockEntity(p) instanceof WarehouseBlockEntity b ? b.owed(key) : 0;
            long kept = l.getBlockEntity(p) instanceof WarehouseBlockEntity b ? b.kept().getOrDefault(key, 0L) : 0;
            if (n != 0 || due != 0 || kept != 0) {
                t.append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ()).append(" = ").append(n).append(due == 0 ? "" : " dû " + due).append(kept == 0 ? "" : " à part " + kept).append(", ");
            }
        }
        for (var p : WarehouseService.get(l.getServer()).porters()) {
            t.append("robot ").append(p.cargo.getOrDefault(key, 0L));
        }
        for (ItemEntity i : l.getEntitiesOfClass(ItemEntity.class, new AABB(at(-40, -200, -40), at(LENGTH + 40, 100, 40)), i -> key.matches(i.getItem()))) {
            t.append(", au sol ").append(i.getItem().getCount()).append(" en ").append(i.position());
        }
        return t.toString();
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
        for (int x : new int[] {OUT_X, IN_X}) {
            l.setBlock(at(x, 0, 1), facing(x == OUT_X ? WarehouseContent.EXPORTER.get() : WarehouseContent.IMPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH), Block.UPDATE_ALL);
            l.setBlock(at(x, 0, 2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        }
        l.setBlock(at(PACK_X, 0, 1), facing(WarehouseContent.CRAFT_STATION.get(), Direction.NORTH), Block.UPDATE_ALL);
        l.setBlock(at(UNPACK_X, 0, 1), facing(WarehouseContent.CRAFT_STATION.get(), Direction.NORTH), Block.UPDATE_ALL);
        l.setBlock(at(MELT_X, 0, 2), Blocks.BLAST_FURNACE.defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(at(MELT_X, 0, 1), facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, Direction.SOUTH), Block.UPDATE_ALL);
        l.setBlock(at(DONE_X, 0, 1), facing(WarehouseContent.OUTPUT.get(), Direction.NORTH), Block.UPDATE_ALL);
        l.setBlock(at(DESK_X, 0, 1), facing(WarehouseContent.REGISTRAR.get(), Direction.NORTH), Block.UPDATE_ALL);
        ServerLevel nether = l.getServer().getLevel(Level.NETHER);
        nether.setBlock(at(0, 0, 0), facing(WarehouseContent.REMOTE.get(), Direction.NORTH), Block.UPDATE_ALL);
        ItemStack chip = new ItemStack(WarehouseContent.CHIP.get());
        ChipItem.write(chip, WarehouseService.get(l.getServer()).links().create((RegistrarBlockEntity) l.getBlockEntity(at(DESK_X, 0, 1))));
        remote(l).chip().setStackInSlot(0, chip);
        PortBlockEntity out = (PortBlockEntity) l.getBlockEntity(at(OUT_X, 0, 1));
        out.choose(IRON.stack(1));
        out.choose(GOLD.stack(1));
        out.setKeep(300);
        for (int x : new int[] {2, 3, LENGTH - 2, LENGTH - 1}) {
            for (int y = 0; y < 3; y++) {
                l.setBlock(at(x, y, -1), facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH), Block.UPDATE_ALL);
            }
        }
        for (BlockPos q : List.of(at(POOL_X, 0, 1), at(DRAW_X, 0, 2))) {
            l.setBlock(q, BuiltInRegistries.BLOCK.get(new ResourceLocation("create", "fluid_tank")).defaultBlockState(), Block.UPDATE_ALL);
        }
        l.setBlock(at(POUR_X, 0, 1), facing(WarehouseContent.EXPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.EAST), Block.UPDATE_ALL);
        l.setBlock(at(DRAW_X, 0, 1), facing(WarehouseContent.IMPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH), Block.UPDATE_ALL);
        ((PortBlockEntity) l.getBlockEntity(at(POUR_X, 0, 1))).choose(new ItemStack(Items.WATER_BUCKET));
        for (int x : new int[] {5, LENGTH - 4}) {
            l.setBlock(at(x, 0, -1), facing(WarehouseContent.TANK.get(), Direction.SOUTH), Block.UPDATE_ALL);
            long in = ((TankBlockEntity) l.getBlockEntity(at(x, 0, -1))).handInsert(0, water(), WATERS / 2);
            if (in != WATERS / 2) {
                throw new IllegalStateException("eau de départ incomplète : " + in);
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
        ((RackBlockEntity) l.getBlockEntity(at(3, 2, -1))).handInsert(2, RAW, RAWS);
        ((RackBlockEntity) l.getBlockEntity(at(LENGTH - 1, 2, -1))).handInsert(2, COAL, 512);
        if (iron + gold > 0) {
            throw new IllegalStateException("stock de départ incomplet : " + iron + " fer, " + gold + " or");
        }
    }
}
