package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.warehouse.Guest;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.garage.Beacon;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlock;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;

/** L'Entrepôt, étape 8 (M29) : droits, panier, réglages des ports, gyrophares, Terminal le plus proche. */
final class WarehouseComfortScenario extends WarehouseCraftScenario {

    private static final BlockPos HUB = new BlockPos(9, 0, WORK + 1), PORT = new BlockPos(3, 0, WORK + 1), GARAGE = new BlockPos(1, 0, RACKS);
    private static final String[] BASKET = {"minecraft:iron_ingot", "minecraft:oak_planks", "minecraft:redstone", "minecraft:diamond"};

    private volatile boolean yes;

    WarehouseComfortScenario() {
        super("entrepot-8");
    }

    private void comfort(ServerLevel l, ServerPlayer p) {
        put(l, HUB, facing(WarehouseContent.HUB.get(), Direction.NORTH));
        set(l, PORT.getX(), 0, PORT.getZ(), facing(WarehouseContent.EXPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
        set(l, PORT.getX(), 0, PORT.getZ() + 1, Blocks.CHEST.defaultBlockState());
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(EAST + 2, 1, 11))) {
            var st = l.getBlockState(q);
            if (st.is(WarehouseContent.CABLE.get()) || st.is(WarehouseContent.RAIL.get())) {
                l.setBlock(q, Block.updateFromNeighbourShapes(st, l, q), Block.UPDATE_ALL);
            }
            if (l.getBlockEntity(q) instanceof WarehouseBlockEntity be && be.owner() == null) {
                be.setOwner(p);
            }
        }
        this.<PortBlockEntity>tile(l, PORT).choose(new ItemStack(FilmActions.item("minecraft:copper_ingot")));
        this.<PortBlockEntity>tile(l, PORT).setUpTo(64);
        WarehouseService s = WarehouseService.get(p.server);
        s.welcome(p.getUUID(), new Guest(UUIDUtil.createOfflinePlayerUUID("Maëlle"), "Maëlle", Guest.START).with(WarehouseRight.CRAFT, true));
        s.welcome(p.getUUID(), new Guest(UUIDUtil.createOfflinePlayerUUID("Noé"), "Noé", Guest.START));
    }

    private void crew(ServerPlayer p) {
        EconomyService.get(p.server).credit(p.getUUID(), 10_000_000, TxType.ADMIN, "film");
        var r = CrewService.get(p.server).found(p, "Les Éclaireurs", "ÉCLR", new Crest("star", "moon", 0x3EE6C4, 0xFFD27A));
        if (CrewService.get(p.server).of(p.getUUID()).isEmpty()) {
            throw new IllegalStateException("Équipage non fondé : " + r);
        }
    }

    private boolean ask(Minecraft mc, java.util.function.BiPredicate<ServerLevel, ServerPlayer> q) {
        server(mc, (l, p) -> yes = q.test(l, p));
        return yes;
    }

    private boolean there(Minecraft mc, String id, long n) {
        return ask(mc, (l, p) -> Bins.count(this.<HubBlockEntity>tile(l, HUB).output(), key(id)) >= n);
    }

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 4000);
        faire(s, "Le confort", mc -> server(mc, this::comfort), 4000);
        faire(s, "Contrôle", mc -> server(mc, (l, p) -> check(l)), 500);

        // les droits
        open(s, "Le Panneau", PANEL, 2.9);
        faire(s, "Accès", mc -> tab(mc, "access"), 2500);
        photo(s, "acces-liste");
        faire(s, "Un droit de plus", mc -> page(mc, "var r=document.querySelectorAll('#access .guest, #access .row');r=r[r.length-1];var b=r?r.querySelectorAll('button'):[];if(b[3])b[3].click();"), 2000);
        photo(s, "acces-droit");
        close(s);
        faire(s, "Un Équipage", mc -> server(mc, (l, p) -> crew(p)), 1500);
        open(s, "Le Panneau, Équipage", PANEL, 2.9);
        faire(s, "Accès, par rang", mc -> tab(mc, "access"), 3000);
        photo(s, "acces-rangs");
        close(s);

        // le panier
        open(s, "Le Hub", HUB, 2.6);
        for (String id : BASKET) {
            pick(s, id, 500);
            faire(s, "Au panier : " + id, mc -> page(mc, "document.querySelector('#ask .sq').click();"), 700);
        }
        photo(s, "panier");
        faire(s, "Garder le panier", mc -> page(mc, "document.querySelector('#cart .sq').click();"), 900);
        faire(s, "Son nom", mc -> page(mc, "var i=document.getElementById('name');i.value='Chantier';i.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',keyCode:13}));"), 1500);
        faire(s, "Demander le panier", mc -> page(mc, "document.querySelector('#cart .seve').click();"), 2500);
        photo(s, "panier-garde");
        close(s);
        follow(s, "Une seule tournée", 1.2, 2.4, 6, mc -> there(mc, BASKET[3], 1));
        until(s, "Tout est là", 60, true, mc -> there(mc, BASKET[0], 1) && there(mc, BASKET[1], 1) && there(mc, BASKET[2], 1) && there(mc, BASKET[3], 1));

        // les ports
        open(s, "L'Exporteur", PORT.south(), 2.6);
        photo(s, "port-coffre");
        close(s);
        view(s, "Devant l'Exporteur", false, 200);
        stand(s, "Devant l'Exporteur, posé", PORT.getX() - 1.4, PORT.getZ() + 1.6, PORT.getX() + .5, .6, PORT.getZ() + .5, 900);
        FilmKit.souple(s, "Ses réglages", mc -> FilmActions.useBlock(mc, at(PORT.getX(), 0, PORT.getZ())), FilmActions::painted, 15_000, 1500);
        faire(s, "Au plus", mc -> page(mc, "var i=document.querySelector('#most input');i.focus();i.value='128';i.dispatchEvent(new Event('input'));i.dispatchEvent(new Event('change'));i.blur();"), 1800);
        faire(s, "Usés", mc -> page(mc, "document.getElementById('wear').click();"), 1200);
        photo(s, "port");
        faire(s, "Seulement neufs", mc -> page(mc, "document.getElementById('wear').click();"), 800);
        close(s);

        // les gyrophares
        faire(s, "Beaucoup de demandes", mc -> server(mc, (l, p) -> {
            HubBlockEntity hub = tile(l, HUB);
            for (String id : java.util.Arrays.copyOf(goods(), 12)) { // le retrait n'a que 18 cases, et le panier y est encore
                ItemKey k = key(id);
                WarehouseService.get(p.server).ask(p, hub, java.util.Map.of(k, 8L));
            }
        }), 300);
        until(s, "Orange", 30, true, mc -> ask(mc, (l, p) -> l.getBlockState(at(GARAGE.getX(), 0, GARAGE.getZ())).getValue(GarageBlock.BEACON) == Beacon.WAITING));
        move(s, "Le gyrophare", 5000, k -> abs(4.3 - .9 * k, 2.3, 4.6 - .7 * k), k -> abs(1.5, 1, 2.5));
        photo(s, "gyrophare");
        until(s, "Tout se calme", 85, false, this::calm);
        faire(s, "Ce qui reste", mc -> server(mc, (l, p) -> WarehouseService.get(p.server).porters().forEach(x -> org.apache.logging.log4j.LogManager.getLogger("skyzer-film").info("[film] Porteur {} : {}, porte {}, {}",
                x.id, x.trip == null ? "rien" : x.trip.kind + " " + x.trip.stops, x.cargo, x.problem))), 100);
        until(s, "Tout est calme", 85, true, this::calm);

        // une icône vide a été vue dans cette recherche : le journal donne son nom
        open(s, "Le Panneau, recherche", PANEL, 2.9);
        faire(s, "Chercher Coffre", mc -> page(mc, "var i=document.getElementById('search');i.value='Coffre';i.dispatchEvent(new Event('input'));"), 4000);
        photo(s, "coffre");
        close(s);

        move(s, "Fin", 6000, k -> abs(24 - 10 * k, 4.6, 14 - 1.5 * k), k -> abs(15 - 4 * k, 1, 5));
        photo(s, "fin");
    }
}
