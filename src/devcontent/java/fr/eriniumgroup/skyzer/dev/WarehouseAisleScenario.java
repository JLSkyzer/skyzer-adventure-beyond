package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.client.warehouse.ClientPorters;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rail.LiftBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.PorterDoorBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.SlopeBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.StraightRailBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.apache.logging.log4j.LogManager;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static fr.eriniumgroup.skyzer.dev.FilmActions.act;
import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmActions.said;
import static fr.eriniumgroup.skyzer.dev.FilmActions.useBlock;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/**
 * L'Entrepôt, étape 2 (M23) : une allée entière. Deux couloirs au sol, une mezzanine, un monte-charge, une pente, une porte,
 * quatre Porteurs, les onze paliers de racks, le Panneau.
 */
final class WarehouseAisleScenario extends WarehouseScenario {

    private static final int WEST = 3, EAST = 22, UP = 5;
    private static final String[] STOCK = {"minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:coal", "minecraft:redstone", "minecraft:copper_ingot", "minecraft:lapis_lazuli",
            "minecraft:glass", "minecraft:bread", "minecraft:quartz", "minecraft:emerald", "minecraft:slime_ball", "minecraft:bone", "minecraft:string", "minecraft:leather", "minecraft:sand",
            "minecraft:amethyst_shard", "minecraft:blaze_rod", "minecraft:brick", "minecraft:obsidian", "minecraft:gunpowder", "minecraft:gold_ingot", "create:brass_ingot", "create:andesite_alloy",
            "create:cogwheel", "create:electron_tube", "botania:manasteel_ingot", "ad_astra:steel_ingot", "minecraft:book", "minecraft:arrow", "minecraft:apple", "minecraft:clay_ball", "minecraft:iron_ingot"};
    private static final BlockPos[] GARAGES = {new BlockPos(WEST - 1, 0, 2), new BlockPos(WEST - 1, 0, 5), new BlockPos(0, UP, 2), new BlockPos(EAST + 1, 0, 2)};
    private static final BlockPos HUB = new BlockPos(27, 0, 5), PANEL = new BlockPos(7, 0, 8), KIT_RACK = new BlockPos(11, 1, 4);

    WarehouseAisleScenario() {
        super("entrepot-2");
    }

    // --- décor ---

    private BlockState plain(int x, int y, int z) {
        return (Math.floorMod(x, 5) == 1 ? Blocks.STRIPPED_DARK_OAK_LOG : y == 0 || y == 10 ? Blocks.DEEPSLATE_TILES : Blocks.SMOOTH_STONE).defaultBlockState();
    }

    private void hall(ServerLevel l) {
        for (int x = -4; x <= 30; x++) {
            for (int z = -1; z <= 17; z++) {
                boolean lane = (z == 2 || z == 5) && x >= WEST - 1;
                set(l, x, -1, z, (lane ? Blocks.POLISHED_ANDESITE : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                boolean light = Math.floorMod(x, 4) == 2 && Math.floorMod(z, 4) == 1;
                set(l, x, 11, z, (light ? Blocks.SEA_LANTERN : Math.floorMod(x, 5) == 1 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_PLANKS).defaultBlockState());
                for (int y = 0; y <= 10 && (x == -4 || x == 30 || z == -1 || z == 17); y++) {
                    set(l, x, y, z, plain(x, y, z));
                }
            }
        }
        for (int x = -3; x < EAST; x++) {
            set(l, x, UP - 1, 2, Blocks.DARK_OAK_PLANKS.defaultBlockState());
            for (int y = 0; y <= 10; y++) {
                set(l, x, y, 0, (y == UP - 1 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DEEPSLATE_TILES).defaultBlockState());
            }
        }
        // la salle d'échange, derrière une cloison percée d'une porte
        for (int z = 0; z <= 16; z++) {
            for (int y = 0; y <= 10; y++) {
                boolean post = z == 4 || z == 6 || y == 2 && z == 5, window = y >= 1 && y <= 3 && (z >= 8 && z <= 14);
                if (z != 5 || y > 1) {
                    set(l, 24, y, z, (post && y <= 2 ? Blocks.GOLD_BLOCK : window ? Blocks.GLASS : Blocks.SMOOTH_STONE).defaultBlockState());
                }
            }
        }
    }

    private void rail(ServerLevel l, int x, int y, int z) {
        set(l, x, y, z, WarehouseContent.RAIL.get().defaultBlockState().setValue(RailBlock.CABLE, true));
    }

    private void rack(ServerLevel l, int x, int y, int z, Direction d, RackTier t) {
        set(l, x, y, z, facing(WarehouseContent.rack(t), d));
    }

    private void aisle(ServerLevel l, ServerPlayer p) {
        RackTier[] tiers = RackTier.values();
        for (int x = WEST + 1; x < EAST - 1; x++) {
            int step = (x - WEST - 1) / 2;
            for (int y = 0; y < 3; y++) {
                rack(l, x, y, 1, Direction.SOUTH, RackTier.BASE);
                rack(l, x, y, 3, Direction.NORTH, RackTier.BASE);
                rack(l, x, y, 4, Direction.SOUTH, tiers[Math.min(tiers.length - 1, 1 + step)]);
                rack(l, x, UP + y, 1, Direction.SOUTH, tiers[Math.min(tiers.length - 1, 1 + (step + y) % (tiers.length - 1))]);
            }
            for (int y = 3; y < UP; y++) {
                set(l, x, y, 1, Blocks.DEEPSLATE_TILES.defaultBlockState());
            }
        }
        for (int x = WEST; x <= EAST; x++) {
            if (x < EAST) {
                rail(l, x, 0, 2);
            }
            rail(l, x, 0, 5);
        }
        for (int x : new int[] {WEST, EAST}) {
            rail(l, x, 0, 3);
            rail(l, x, 0, 4);
        }
        rail(l, 23, 0, 5);
        rail(l, 25, 0, 5);
        rail(l, 26, 0, 5);
        BlockState door = WarehouseContent.DOOR.get().defaultBlockState().setValue(PorterDoorBlock.FACING, Direction.EAST);
        set(l, 24, 0, 5, door);
        set(l, 24, 1, 5, door.setValue(PorterDoorBlock.HALF, DoubleBlockHalf.UPPER));
        // mezzanine : le monte-charge d'un côté, la pente de l'autre
        for (int y = 0; y <= UP; y++) {
            set(l, EAST, y, 2, WarehouseContent.LIFT.get().defaultBlockState().setValue(LiftBlock.FOOT, y == 0));
        }
        for (int x = 1; x < EAST; x++) {
            rail(l, x, UP, 2);
        }
        for (int i = 0; i < UP; i++) {
            set(l, 1, i, 7 - i, WarehouseContent.SLOPE.get().defaultBlockState().setValue(SlopeBlock.FACING, Direction.NORTH));
            for (int y = 0; y < i; y++) {
                set(l, 1, y, 7 - i, (y == i - 1 ? Blocks.DARK_OAK_PLANKS : Blocks.STRIPPED_DARK_OAK_LOG).defaultBlockState());
            }
        }
        for (int x = 1; x <= WEST; x++) {
            rail(l, x, 0, 8);
        }
        rail(l, WEST, 0, 6);
        rail(l, WEST, 0, 7);
        set(l, WEST, 0, 7, WarehouseContent.SIGNAL.get().defaultBlockState().setValue(StraightRailBlock.FACING, Direction.NORTH));
        BlockState cable = WarehouseContent.CABLE.get().defaultBlockState();
        for (int y = 0; y <= UP; y++) {
            set(l, WEST, y, 1, cable);
        }
        set(l, EAST + 1, 0, 3, cable);
        for (int x = WEST + 1; x <= PANEL.getX(); x++) {
            set(l, x, 0, x == PANEL.getX() ? 7 : 6, cable);
        }
        set(l, PANEL.getX(), 0, 6, cable);
        set(l, PANEL.getX(), 0, 8, facing(WarehouseContent.PANEL.get(), Direction.SOUTH));
        rack(l, KIT_RACK.getX(), KIT_RACK.getY(), KIT_RACK.getZ(), Direction.SOUTH, RackTier.BASE);
        Direction[] out = {Direction.EAST, Direction.EAST, Direction.EAST, Direction.WEST};
        for (int i = 0; i < GARAGES.length; i++) {
            BlockPos g = GARAGES[i];
            set(l, g.getX(), g.getY(), g.getZ(), facing(WarehouseContent.GARAGE.get(), out[i]));
        }
        set(l, HUB.getX(), 0, HUB.getZ(), facing(WarehouseContent.HUB.get(), Direction.WEST));
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(28, UP + 1, 9))) {
            BlockState st = l.getBlockState(q);
            if (st.is(WarehouseContent.CABLE.get()) || st.is(WarehouseContent.RAIL.get())) {
                l.setBlock(q, Block.updateFromNeighbourShapes(st, l, q), Block.UPDATE_ALL);
            }
        }
        // lumière du hall : des blocs invisibles, là où aucun robot ne passe
        for (BlockPos q : BlockPos.betweenClosed(at(-2, 0, 0), at(29, 9, 16))) {
            BlockPos o = q.subtract(base);
            if (Math.floorMod(o.getX(), 4) == 1 && Math.floorMod(o.getZ(), 4) == 3 && Math.floorMod(o.getY(), 4) == 3 && l.getBlockState(q).isAir()) {
                l.setBlock(q, Blocks.LIGHT.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        Random r = new Random(11);
        int[] next = {0};
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(28, UP + 3, 9))) {
            if (l.getBlockEntity(q) instanceof WarehouseBlockEntity be) {
                be.setOwner(p);
                if (be instanceof RackBlockEntity rack) {
                    int slots = q.equals(at(KIT_RACK.getX(), KIT_RACK.getY(), KIT_RACK.getZ())) ? 4 : 1 + r.nextInt(4);
                    for (int i = 0; i < slots; i++) {
                        ItemKey k = ItemKey.of(new ItemStack(FilmActions.item(STOCK[next[0]++ % STOCK.length])));
                        rack.handInsert(i, k, (1 + r.nextInt(6)) * (long) k.maxStack() + r.nextInt(k.maxStack()));
                    }
                } else if (be instanceof GarageBlockEntity g) {
                    g.setEnergy(g.capacity());
                }
            }
        }
        ((RackBlockEntity) l.getBlockEntity(at(12, UP + 1, 1))).handInsert(3, ItemKey.of(new ItemStack(Items.DIAMOND)), 256);
    }

    // --- service ---

    private HubBlockEntity hub(ServerLevel l) {
        return (HubBlockEntity) l.getBlockEntity(at(HUB.getX(), 0, HUB.getZ()));
    }

    private void ask(ServerLevel l, ServerPlayer p, String item, int n) {
        var got = WarehouseService.get(p.server).ask(p, hub(l), ItemKey.of(new ItemStack(FilmActions.item(item))), n);
        LogManager.getLogger("skyzer-film").info("[film] demande de {} {} : {} ({})", n, item, got.count(), got.message().getString());
    }

    /** Du travail pour tout le monde : dix demandes et un dépôt varié. */
    private void busy(ServerLevel l, ServerPlayer p, int from) {
        for (int i = 0; i < 9; i++) {
            ask(l, p, STOCK[(from + i * 4) % STOCK.length], 24 + 8 * i);
            hub(l).input().insertItem(i, new ItemStack(FilmActions.item(STOCK[(from + 1 + i * 3) % STOCK.length]), 32), false);
        }
    }

    private void emptyHub(ServerLevel l) {
        for (int i = 0; i < HubBlockEntity.SLOTS; i++) {
            hub(l).output().extractItem(i, 64, false);
        }
    }

    private void check(ServerLevel l) {
        WarehouseNet net = WarehouseService.get(l.getServer()).net(hub(l));
        long bad = net == null ? -1 : net.stores.values().stream().filter(b -> b.status() != BlockStatus.OK).count();
        LogManager.getLogger("skyzer-film").info("[film] allée : {} racks, {} Garages, {} rails, {} blocs en défaut", net == null ? 0 : net.racks.size(), net == null ? 0 : net.garages.size(),
                net == null ? 0 : net.rails.cells().size(), bad);
        if (net == null || net.garages.size() != 4) {
            throw new IllegalStateException("allée mal reliée");
        }
        net.stores.values().stream().filter(b -> b.status() != BlockStatus.OK).limit(8)
                .forEach(b -> LogManager.getLogger("skyzer-film").warn("[film] {} : {}", b.getBlockPos().subtract(base), b.status()));
    }

    /** Le premier Porteur qui fait ce qu'on veut montrer, gardé jusqu'à la fin du plan. */
    private Supplier<S2CPorters.Track> first(Predicate<Pose> shows) {
        java.util.UUID[] id = new java.util.UUID[1];
        return () -> {
            Map<java.util.UUID, S2CPorters.Track> all = ClientPorters.tracks();
            double now = ClientPorters.now(Minecraft.getInstance().level, 0);
            if (id[0] == null) {
                id[0] = all.entrySet().stream().filter(e -> shows.test(e.getValue().motion().at(now))).map(Map.Entry::getKey).findFirst().orElse(null);
            }
            return all.get(id[0]);
        };
    }

    /** Attend qu'un Porteur soit là, caméra posée ; sans lui, le film échoue. */
    private void await(List<FilmStep> s, String name, Predicate<Pose> shows) {
        long[] from = new long[1];
        s.add(FilmStep.of(name, mc -> from[0] = System.nanoTime()).until(mc -> {
            double now = ClientPorters.now(mc.level, 0);
            if (System.nanoTime() - from[0] > 60e9) {
                throw new IllegalStateException(name + " : personne n'est venu en 60 s");
            }
            return ClientPorters.tracks().values().stream().anyMatch(t -> shows.test(t.motion().at(now)));
        }).hold(0));
    }

    private Predicate<Minecraft> after(double seconds) {
        long[] from = new long[1];
        return mc -> {
            from[0] = from[0] == 0 ? System.nanoTime() : from[0];
            return System.nanoTime() - from[0] > seconds * 1e9;
        };
    }

    private void hold(Minecraft mc, ItemStack stack) {
        server(mc, (l, p) -> p.getInventory().setItem(p.getInventory().selected, stack));
    }

    // --- histoire ---

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'allée", mc -> server(mc, this::aisle), 6000);
        faire(s, "Contrôle", mc -> server(mc, (l, p) -> check(l)), 500);
        faire(s, "Au travail", mc -> server(mc, (l, p) -> busy(l, p, 0)), 5000);
        view(s, "Caméra libre", true, 200);

        move(s, "L'allée entière", 11_000, k -> abs(-1 + 15 * k, 8.2 - 2.4 * k, 15.5 - 2 * k), k -> abs(8 + 6 * k, 2.6, 2.5));
        photo(s, "allee");
        move(s, "Les paliers", 8000, k -> abs(5 + 14 * k, 1.7, 8.2), k -> abs(5.6 + 14 * k, 1.45, 4.5));
        photo(s, "paliers");

        faire(s, "Encore du travail", mc -> server(mc, (l, p) -> {
            emptyHub(l);
            busy(l, p, 13);
        }), 100);
        stand(s, "Devant le monte-charge", 19.2, 8, 22.2, 3, 2.5, 200);
        await(s, "Un Porteur au monte-charge", p -> p.y() - base.getY() > .3 && p.x() - base.getX() > EAST);
        follow(s, "Il monte", -3.2, 1.2, 5.6, first(p -> p.y() - base.getY() > .3 && p.x() - base.getX() > EAST), false, after(9));
        photo(s, "monte-charge");
        stand(s, "Devant la pente", 7, 11.5, 1.5, 2.6, 5, 200);
        await(s, "Un Porteur sur la pente", p -> p.x() - base.getX() < 2 && p.z() - base.getZ() > 3.2 && p.z() - base.getZ() < 7.6);
        move(s, "La pente", 7000, k -> abs(7 - 1.4 * k, 3.2, 11.5 - k), k -> abs(1.5, 2.4, 5));
        photo(s, "pente");
        view(s, "Près de la porte", true, 100);
        await(s, "Un Porteur à la porte", p -> Math.abs(p.x() - base.getX() - 23) < 1.4 && Math.abs(p.z() - base.getZ() - 5.5) < .5);
        move(s, "La porte", 6000, k -> abs(20.6 + .8 * k, 1.9, 8.4), k -> abs(24.4, .9, 5.5));
        photo(s, "porte");
        follow(s, "Croisement", -2.2, 2.2, 5.2, first(p -> p.z() - base.getZ() > 4 && p.y() - base.getY() < .5), false, after(9));
        photo(s, "croisement");

        view(s, "Les kits", false, 300);
        stand(s, "Devant un rack", 11.8, 8.1, 11.5, 1.5, 5, 900);
        RackTier[] tiers = RackTier.values();
        for (int i = 1; i < tiers.length; i++) {
            RackTier t = tiers[i];
            faire(s, "Kit " + t, mc -> hold(mc, new ItemStack(WarehouseContent.kit(t))), 450);
            faire(s, "Posé", mc -> useBlock(mc, at(KIT_RACK.getX(), KIT_RACK.getY(), KIT_RACK.getZ())), 550);
            if (i == 1 || i == 5) {
                photo(s, "kit-" + i);
            }
        }
        photo(s, "kit-dernier");

        faire(s, "Encore du travail", mc -> {
            hold(mc, ItemStack.EMPTY);
            server(mc, (l, p) -> {
                emptyHub(l);
                busy(l, p, 6);
            });
        }, 300);
        stand(s, "Devant le Panneau", 7.5, 10.9, 7.5, 1, 8.5, 1500);
        photo(s, "panneau-bloc");
        souple(s, "Le Panneau", mc -> useBlock(mc, at(PANEL.getX(), 0, PANEL.getZ())), FilmActions::painted, 15_000, 5000);
        photo(s, "panneau");
        faire(s, "L'étage", mc -> act(mc, ".floors .chip:last-child", ".floors .chip:last-child"), 2500);
        photo(s, "panneau-etage");
        faire(s, "Un Porteur", mc -> act(mc, ".ents button::" + said("warehouse.panel.robots"), "2@.rows .row"), 1800);
        faire(s, "Sa zone", mc -> act(mc, ".card .chip::" + said("warehouse.panel.zone")), 1200);
        photo(s, "panneau-zone-avant");
        faire(s, "Tracée à la souris", mc -> page(mc, """
                (function(){var c=document.querySelector('.plan canvas'),r=c.getBoundingClientRect(),n=0;
                function e(t,x,y,o){o.dispatchEvent(new MouseEvent(t,{bubbles:true,clientX:x,clientY:y,button:0}));}
                var x0=r.left+r.width*.3,y0=r.top+r.height*.2,x1=r.left+r.width*.6,y1=r.top+r.height*.62;
                e('mousedown',x0,y0,c);var t=setInterval(function(){n+=.05;e('mousemove',x0+(x1-x0)*n,y0+(y1-y0)*n,window);
                if(n>=1){clearInterval(t);e('mouseup',x1,y1,window);}},60);})();"""), 3000);
        photo(s, "panneau-zone");
        faire(s, "Recherche", mc -> act(mc, ".card .chip::" + said("warehouse.panel.everywhere"), ".ents button::" + said("warehouse.panel.stock"), "[data-f=q]>>diam", ".cell::" + WarehouseCraftScenario.name("minecraft:diamond")), 2000);
        faire(s, "Où est-ce", mc -> act(mc, ".alts button::" + said("warehouse.panel.on_plan")), 2200);
        photo(s, "ou-est-ce");
        faire(s, "Montrer", mc -> act(mc, ".ents button::" + said("warehouse.panel.stock"), ".alts button::" + said("warehouse.panel.show")), 600);
        souple(s, "Le Panneau se ferme", mc -> {}, mc -> mc.screen == null, 5000, 100);
        move(s, "Le rack brille", 5000, k -> abs(7.5 + 1.5 * k, 1.62 + k, 10.9 + 1.5 * k), k -> abs(9 + 3.5 * k, 3 + 3.5 * k, 2));
        photo(s, "brille");

        faire(s, "Un moteur rapide", mc -> {
            hold(mc, new ItemStack(WarehouseContent.MOTOR.get(), 3));
            aim(mc, abs(4.6, 1.62, 7.4), abs(2.6, .5, 5.5));
        }, 900);
        for (int i = 0; i < GarageUpgradeItem.MAX; i++) {
            faire(s, "Posé", mc -> useBlock(mc, at(GARAGES[1].getX(), 0, GARAGES[1].getZ())), 700);
        }
        photo(s, "moteur");
        faire(s, "Dernier service", mc -> {
            hold(mc, ItemStack.EMPTY);
            server(mc, (l, p) -> {
                emptyHub(l);
                busy(l, p, 20);
            });
        }, 200);
        view(s, "Caméra libre", true, 100);
        move(s, "Toute l'allée au travail", 14_000, k -> abs(21 - 17 * k, 3.6 + 4 * k, 13 + 2.5 * k), k -> abs(15 - 5 * k, 2.4, 3));
        photo(s, "fin");
        faire(s, "Compte", mc -> server(mc, (l, p) -> {
            WarehouseNet net = WarehouseService.get(p.server).net(hub(l));
            LogManager.getLogger("skyzer-film").info("[film] circulation : {} passage(s) en force", net.traffic.forced());
            check(l);
        }), 500);
    }
}
