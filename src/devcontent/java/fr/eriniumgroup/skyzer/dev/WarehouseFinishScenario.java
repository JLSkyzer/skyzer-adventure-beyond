package fr.eriniumgroup.skyzer.dev;

import org.jetbrains.annotations.Nullable;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import fr.eriniumgroup.skyzer.client.warehouse.ClientPorters;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.contracts.web.ContractsScreen;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.AutomationMenu;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.TankBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.screen.ScreenBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

import java.util.List;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/** L'Entrepôt, étape 7 (M28) : fluides, écrans muraux, promenade sur un Porteur, Contrat livré, journal. */
final class WarehouseFinishScenario extends WarehouseCraftScenario {

    private static final int WALL = 16;
    private static final BlockPos TANK = new BlockPos(12, 0, RACKS - 1);
    private static final String GOLD = "minecraft:gold_ingot", TNT = "minecraft:tnt", CRUSHER = "mekanism:crusher";
    /** Machines de Mekanism, alimentées à chaque tick : l'énergie n'est pas le sujet du film. */
    private static final int[] POWERED = {MELT[1], MELT[2], MELT[3]};

    private volatile boolean yes;
    private volatile UUID contract;
    private volatile String card = "";
    @Nullable private UUID shown;
    private long traced, held;

    WarehouseFinishScenario() {
        super("entrepot-7");
    }

    /** Un joueur sans Équipage a des Porteurs sans blason : il en fonde un. */
    private void crew(ServerPlayer p) {
        EconomyService.get(p.server).credit(p.getUUID(), 10_000_000, TxType.ADMIN, "film");
        var r = CrewService.get(p.server).found(p, "Les Éclaireurs", "ÉCLR", new Crest("star", "moon", 0x3EE6C4, 0xFFD27A));
        if (CrewService.get(p.server).of(p.getUUID()).isEmpty()) {
            throw new IllegalStateException("Équipage non fondé : " + r);
        }
    }

    /** Une machine de Mekanism : faces ouvertes (entrée et sortie), huit améliorations de vitesse. */
    private void machine(ServerLevel l, int x, String id) {
        BlockState st = FilmActions.block(id).defaultBlockState();
        set(l, x, 0, WORK + 2, st.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? st.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH) : st);
        BlockEntity be = l.getBlockEntity(at(x, 0, WORK + 2));
        CompoundTag t = be.saveWithoutMetadata(), config = t.getCompound("componentConfig"), sides = new CompoundTag(), up = new CompoundTag(), speed = new CompoundTag();
        for (int i = 0; i < 6; i++) {
            sides.putInt("side" + i, 7);
        }
        config.put("config6", sides);
        t.put("componentConfig", config);
        speed.putInt("type", 0);
        speed.putInt("amount", 8);
        ListTag list = new ListTag();
        list.add(speed);
        up.put("upgrades", list);
        t.put("componentUpgrade", up);
        be.load(t);
        be.setChanged();
    }

    private void feed(TickEvent.LevelTickEvent e) {
        if (e.phase == TickEvent.Phase.START && e.level instanceof ServerLevel l && l.dimension() == ServerLevel.OVERWORLD) {
            for (int x : POWERED) {
                BlockEntity be = l.isLoaded(at(x, 0, WORK + 2)) ? l.getBlockEntity(at(x, 0, WORK + 2)) : null;
                for (Direction d : be == null ? new Direction[0] : Direction.values()) {
                    be.getCapability(ForgeCapabilities.ENERGY, d).ifPresent(h -> h.receiveEnergy(Integer.MAX_VALUE, false));
                }
            }
        }
    }

    private void finish(ServerLevel l, ServerPlayer p) {
        crew(p);
        machine(l, POWERED[0], CRUSHER);
        machine(l, POWERED[1], "mekanism:enrichment_chamber");
        machine(l, POWERED[2], CRUSHER);
        MinecraftForge.EVENT_BUS.addListener(this::feed);
        for (int x = 11; x <= 13; x++) {
            put(l, new BlockPos(x, 0, RACKS - 1), facing(WarehouseContent.TANK.get(), Direction.SOUTH));
        }
        source(l, 11);
        source(l, 14);
        int side = CARDS.getX() + 1; // à côté de la Station : devant elle, le joueur se tient debout
        for (int x = 5; x <= side; x++) {
            set(l, x, 0, WALL, WarehouseContent.CABLE.get().defaultBlockState());
        }
        for (int z = CARDS.getZ(); z < WALL; z++) {
            set(l, side, 0, z, WarehouseContent.CABLE.get().defaultBlockState());
        }
        screen(l, 10, 5, 3);
        screen(l, 16, 3, 2);
        screen(l, 6, 3, 2);
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(EAST + 2, 3, WALL))) {
            var st = l.getBlockState(q);
            if (st.is(WarehouseContent.CABLE.get()) || st.is(WarehouseContent.RAIL.get())) {
                l.setBlock(q, Block.updateFromNeighbourShapes(st, l, q), Block.UPDATE_ALL);
            }
            if (l.getBlockEntity(q) instanceof WarehouseBlockEntity be && be.owner() == null) {
                be.setOwner(p);
            }
        }
        whole(l, 16).next();
        whole(l, 6).next();
        whole(l, 6).next();
    }

    /** Un réservoir de Create, et l'Importeur qui le vide. */
    private void source(ServerLevel l, int x) {
        set(l, x, 0, RACKS + 2, BuiltInRegistries.BLOCK.get(new ResourceLocation("create", "fluid_tank")).defaultBlockState());
        set(l, x, 0, RACKS + 1, facing(WarehouseContent.IMPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
    }

    /** Une fois la caméra en place : les Porteurs partent aussitôt. */
    private void pour(ServerLevel l, int x, Fluid fluid) {
        l.getBlockEntity(at(x, 0, RACKS + 2)).getCapability(ForgeCapabilities.FLUID_HANDLER)
                .ifPresent(h -> h.fill(new FluidStack(fluid, 8000), IFluidHandler.FluidAction.EXECUTE));
    }

    private void screen(ServerLevel l, int x, int w, int h) {
        for (int i = 0; i < w; i++) {
            for (int y = 1; y <= h; y++) {
                set(l, x + i, y, WALL, facing(WarehouseContent.SCREEN.get(), Direction.NORTH));
            }
        }
    }

    private ScreenBlockEntity whole(ServerLevel l, int x) {
        return this.<ScreenBlockEntity>tile(l, new BlockPos(x, 1, WALL)).whole();
    }

    /** Un Porteur chargé sur la voie des racks : de l'autre côté, la caméra serait dans les machines. */
    @Nullable
    private S2CPorters.Track inFront() {
        double now = ClientPorters.now(Minecraft.getInstance().level, 0);
        return ClientPorters.tracks().values().stream().filter(t -> t.motion().at(now).z() < base.getZ() + RACKS + 1.2 && now < t.motion().end())
                .min(java.util.Comparator.comparing((S2CPorters.Track t) -> t.id().equals(shown) ? 0 : 1).thenComparing(t -> t.cargo().isEmpty())).map(t -> {
                    shown = t.id();
                    return t;
                }).orElse(null);
    }

    /** Cinq secondes sur le même Porteur, pas seulement l'instant où il apparaît. */
    private boolean held() {
        UUID before = shown;
        long now = System.nanoTime();
        if (inFront() == null || !shown.equals(before) || held == 0) {
            held = now;
        }
        return now - held > 5e9;
    }

    /** La TNT est-elle faite ? En attendant, une ligne toutes les 5 s dit ce que font Porteurs, machines et commandes. */
    private boolean tnt(Minecraft mc) {
        if (System.nanoTime() - traced > 5e9) {
            traced = System.nanoTime();
            server(mc, (l, p) -> {
                WarehouseService w = WarehouseService.get(p.server);
                WarehouseNet net = w.net(tile(l, PANEL));
                StringBuilder b = new StringBuilder("[film] suivi");
                w.porters().forEach(q -> b.append(" | P ").append(q.cell().x() - base.getX()).append(',').append(q.cell().z() - base.getZ()).append(' ')
                        .append(q.trip == null ? "-" : q.trip.kind + "x" + q.trip.stops.size()).append(q.waiting ? " attend" : l.getGameTime() < q.motion.end() ? " bouge" : " immobile").append(" porte ").append(q.carrying()));
                net.works.forEach(k -> b.append(" | ").append(k.getBlockPos().getX() - base.getX()).append(' ').append(k.ticket() == null ? "libre" : k.ticket().card().result().key().stack(1).getItem() + "x" + k.ticket().runs() + " " + k.cause()));
                w.orders(net).forEach(o -> b.append(" | ").append(o.card.result().key().stack(1).getItem()).append(' ').append(o.made).append('/').append(o.wanted()).append(' ').append(o.cause));
                org.apache.logging.log4j.LogManager.getLogger("skyzer-film").info(b);
            });
        }
        return made(mc, TNT, 2);
    }

    private boolean ask(Minecraft mc, java.util.function.BiPredicate<ServerLevel, ServerPlayer> q) {
        server(mc, (l, p) -> yes = q.test(l, p));
        return yes;
    }

    private long fluid(ServerLevel l, Fluid f) {
        long n = 0;
        for (int x = 11; x <= 13; x++) {
            n += this.<TankBlockEntity>tile(l, new BlockPos(x, 0, RACKS - 1)).shelf().count(DropItem.key(new FluidStack(f, 1)));
        }
        return n;
    }

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 4000);
        faire(s, "Les finitions", mc -> server(mc, this::finish), 4000);
        faire(s, "Contrôle", mc -> server(mc, (l, p) -> check(l)), 500);

        // les fluides
        view(s, "Caméra libre", true, 200);
        faire(s, "Les réservoirs se remplissent", mc -> server(mc, (l, p) -> {
            pour(l, 11, Fluids.WATER);
            pour(l, 14, Fluids.LAVA);
        }), 100);
        move(s, "Les Cuves", 6000, k -> abs(16 - 2 * k, 2.6 - .8 * k, 6 - 1.4 * k), k -> abs(12.5, .7, 1.9));
        until(s, "Huit seaux d'eau", 90, true, mc -> ask(mc, (l, p) -> fluid(l, Fluids.WATER) >= 4000));
        photo(s, "cuves");
        until(s, "Et de lave", 120, true, mc -> ask(mc, (l, p) -> fluid(l, Fluids.WATER) >= 8000 && fluid(l, Fluids.LAVA) >= 8000));
        photo(s, "cuves-pleines");
        hold(s, "Un seau", Items.WATER_BUCKET, 1, 600);
        view(s, "Devant", false, 200);
        stand(s, "Devant la Cuve", TANK.getX() + .5, 3.4, TANK.getX() + .5, .5, 1.9, 1200);
        faire(s, "Au seau aussi", mc -> {
            yes = false;
            FilmActions.useFront(mc, at(TANK.getX(), 0, TANK.getZ()), Direction.SOUTH);
        }, 2000);
        until(s, "Le seau est versé", 5, true, mc -> ask(mc, (l, p) -> this.<TankBlockEntity>tile(l, TANK).shelf().count(DropItem.key(new FluidStack(Fluids.WATER, 1))) >= 1000));
        photo(s, "seau");

        // Mekanism : la liste des machines, leurs recettes dans JEI, « + » remplit la carte
        open(s, "La Station d'automatisation", CARDS, 2.9);
        faire(s, "La liste des machines", mc -> page(mc, "document.querySelector('#machines .now').click();"), 2500);
        photo(s, "machines");
        faire(s, "Le broyeur", mc -> page(mc, "[].slice.call(document.querySelectorAll('#choices .choice')).filter(function(c){return c.textContent==='" + name(CRUSHER) + "'})[0].click();"), 3500);
        photo(s, "machines-jei");
        faire(s, "Un clic sur « + »", WarehouseJeiScenario.Jei::press, 2500);
        photo(s, "machines-carte");
        faire(s, "Lecture de la carte", mc -> server(mc, (l, p) -> card = p.containerMenu instanceof AutomationMenu a && a.card(l) != null ? a.card(l).machine() : "rien"), 700);
        faire(s, "La carte est pour le broyeur", mc -> {
            if (!card.equals(CRUSHER)) {
                throw new IllegalStateException("carte : " + card);
            }
        }, 100);
        faire(s, "La carte intelligente", mc -> page(mc, "document.querySelector('#machines .now').click();setTimeout(function(){document.querySelectorAll('#choices .choice')[1].click();},900);"), 2500);
        photo(s, "machines-intelligente");
        close(s);

        // de la TNT à partir de seule pierre
        open(s, "Le Panneau, TNT", PANEL, 2.9);
        faire(s, "Chercher la TNT", mc -> page(mc, "var i=document.getElementById('search');i.value='" + name(TNT) + "';i.dispatchEvent(new Event('input'));"), 1500);
        pick(s, TNT, 1500);
        faire(s, "Combien de TNT", mc -> page(mc, "var i=document.querySelector('#wish input');i.value='2';i.dispatchEvent(new Event('input'));"), 2500);
        photo(s, "tnt-chemin");
        faire(s, "Fabriquer la TNT", mc -> page(mc, "document.querySelector('#wish .seve').click();"), 1500);
        faire(s, "Les étapes de la TNT", mc -> tab(mc, "orders"), 2500);
        faire(s, "En favori", mc -> page(mc, "var a=[].slice.call(document.querySelectorAll('#orders .order')).filter(function(o){return o.querySelector('.kit-icon').alt==='" + name(TNT) + "'})[0];if(a){a.querySelector('.act.star').click();}"), 2000);
        photo(s, "favori");
        close(s);
        follow(s, "Aux couleurs de l'Équipage", .4, 1.9, 4.4, this::inFront, true, mc -> held());
        photo(s, "blason");
        move(s, "Les machines de Mekanism", 9000, k -> abs(18 - 5 * k, 2.2, 11.4 - .6 * k), k -> abs(15 - 1.5 * k, .7, 8));
        photo(s, "mekanism");
        for (String step : new String[]{"La TNT", "La TNT, suite", "La TNT, encore", "La TNT, enfin"}) {
            until(s, step, 85, false, mc -> tnt(mc));
        }
        until(s, "Les deux TNT", 85, true, this::tnt);
        until(s, "Tout est calme", 60, true, this::calm);

        // les écrans
        faire(s, "Des pistons", mc -> server(mc, (l, p) -> WarehouseService.get(p.server).make(p, tile(l, PANEL), key("minecraft:chest"), 6)), 300);
        view(s, "Caméra libre", true, 200);
        move(s, "Les écrans", 7000, k -> abs(7 + 9 * k, 2.2, 10.4 - 1.2 * k), k -> abs(9.5 + 5 * k, 2.2, 16));
        photo(s, "ecrans");
        view(s, "Devant l'écran", false, 200);
        stand(s, "Devant le grand écran", 12.5, 12.6, 12.5, 2.4, 16, 1500);
        faire(s, "Mains vides", mc -> server(mc, (l, p) -> p.getInventory().selected = 8), 200);
        faire(s, "Case vide", mc -> mc.player.getInventory().selected = 8, 500);
        faire(s, "Un clic, les fabrications", mc -> FilmActions.useFront(mc, at(12, 2, WALL), Direction.NORTH), 2500);
        photo(s, "ecran-fabrications");
        faire(s, "Un clic, le plan", mc -> FilmActions.useFront(mc, at(12, 2, WALL), Direction.NORTH), 4500);
        photo(s, "ecran-plan");
        until(s, "Rangé", 90, true, this::calm);

        // la promenade
        stand(s, "Devant un Porteur", 4.5, 4.4, 2.5, .6, 2.5, 1200);
        faire(s, "En selle", mc -> server(mc, (l, p) -> WarehouseService.get(p.server).ride(p, this.<WarehouseBlockEntity>tile(l, new BlockPos(1, 0, RACKS)).storeId())), 1500);
        faire(s, "La promenade", mc -> {
            if (!mc.player.isPassenger()) {
                throw new IllegalStateException("personne n'est monté");
            }
        }, 12_000);
        photo(s, "promenade");
        faire(s, "La promenade, suite", mc -> {}, 5000);
        faire(s, "Descendre", mc -> server(mc, (l, p) -> p.stopRiding()), 1200);

        // un Contrat
        faire(s, "Un Contrat", mc -> server(mc, (l, p) -> {
            ContractService c = ContractService.get(p.server);
            contract = c.addForTest(p, new ContractDraft(SkyzerOrder.ENGRENAGE, ContractPeriod.DAILY, ContractType.DELIVERY, TargetKind.ITEM, GOLD, 32, Difficulty.EASY, false, 1), 100).id;
        }), 300);
        souple(s, "Les Contrats", mc -> server(mc, (l, p) -> ContractsScreen.open(p, null)), FilmActions::painted, 15_000, 2500);
        photo(s, "contrat");
        faire(s, "Depuis l'Entrepôt", mc -> page(mc, "var b=document.querySelector('.card .kit-btn.warehouse');if(b){b.scrollIntoView({block:'center'});b.click();}"), 2500);
        photo(s, "contrat-parti");
        close(s);
        follow(s, "Un Porteur l'emporte", 1.2, 3, 7.5, mc -> ask(mc, (l, p) -> done(p)));
        faire(s, "Contrat rempli", mc -> {}, 2500);

        // le journal
        open(s, "Le Panneau", PANEL, 2.9);
        faire(s, "Le journal", mc -> page(mc, "[].slice.call(document.querySelectorAll('nav button, .tab')).filter(function(b){return b.textContent.trim()==='Journal'})[0].click();"), 3500);
        photo(s, "journal");
        close(s);
        move(s, "Fin", 6000, k -> abs(24 - 10 * k, 4.6, 14 - 1.5 * k), k -> abs(15 - 4 * k, 1, 5));
        photo(s, "fin");
    }

    private boolean done(ServerPlayer p) {
        return ContractService.get(p.server).listOf(p.getUUID()).stream().filter(c -> c.id.equals(contract)).anyMatch((Contract c) -> c.completed);
    }
}
