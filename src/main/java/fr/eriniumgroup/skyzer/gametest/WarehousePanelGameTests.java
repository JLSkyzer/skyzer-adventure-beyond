package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.FloorPlan;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelHandlers;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Stop;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemHandlerHelper;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.GOODS;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.out;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Panneau de gestion (M23) : ce qu'il montre, ce qu'il règle, et qu'aucun objet n'y passe (critère 81). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehousePanelGameTests {

    private static final BlockPos PANEL = new BlockPos(2, 1, 4);

    private WarehousePanelGameTests() {}

    /** L'allée d'essai, un Panneau contre son câble et un joueur devant. */
    private static ServerPlayer open(GameTestHelper h, String name) {
        h.setBlock(PANEL, facing(WarehouseContent.PANEL.get(), Direction.SOUTH));
        ServerPlayer p = TestPlayers.join(h, name);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(PANEL.above()));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    private static void act(ServerPlayer p, String action, String json) {
        WebActionRouter.dispatch(p, new C2SWebAction(PanelHandlers.SCREEN, action, json.replace('\'', '"')));
    }

    private static String zone(GameTestHelper h, BlockPos garage, int from, int to, boolean on) {
        BlockPos a = h.absolutePos(new BlockPos(from, 1, 1)), b = h.absolutePos(new BlockPos(to, 1, 1));
        return "{'id':'" + be(h, garage).storeId() + "','floor':0,'x0':" + a.getX() + ",'z0':" + a.getZ() + ",'x1':" + b.getX() + ",'z1':" + b.getZ() + ",'on':" + on + "}";
    }

    @GameTest(template = "empty11x3x5", timeoutTicks = 200)
    public static void warehouse_panel_shows_and_never_moves_items(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer p = open(h, "wh_panneau");
        ItemKey iron = ItemKey.of(new ItemStack(GOODS[0]));
        RackBlockEntity rack = be(h, new BlockPos(3, 2, 1));
        rack.handInsert(0, iron, 500);
        h.startSequence().thenIdle(5).thenExecute(() -> {
            PanelBlockEntity panel = be(h, PANEL);
            need(h, panel.status() == BlockStatus.OK, "Panneau sans rail : " + panel.status());
            WarehouseNet net = svc(h).net(panel);
            need(h, net == svc(h).net(hub), "le Panneau n'est pas dans l'Entrepôt");
            FloorPlan plan = new FloorPlan(net);
            JsonObject map = plan.map();
            need(h, plan.floors.size() == 1 && map.getAsJsonArray("rails").size() == 9 && map.getAsJsonArray("blocks").size() == 3, "plan : " + map);
            JsonArray racks = plan.racks();
            need(h, racks.size() == 9 && racks.asList().stream().allMatch(r -> r.getAsJsonArray().get(3).getAsInt() == 2), "racks : " + racks);
            JsonArray where = plan.where(java.util.List.of(rack.getBlockPos()));
            need(h, where.size() == 1 && where.get(0).getAsJsonArray().get(0).getAsInt() == rack.getBlockPos().getX(), "où est-ce : " + where);
            StockFeed feed = new StockFeed();
            need(h, feed.diff(svc(h), net).getAsJsonObject(iron.token()).get("n").getAsInt() == 500 && feed.diff(svc(h), net).size() == 0, "stock renvoyé deux fois");
            PanelHandlers.open(p, panel);
            need(h, WebSessions.current(p).filter(PanelHandlers.SCREEN::equals).isPresent(), "écran refusé");
            // demander un objet, un compte faux ou un Garage inconnu : rien ne bouge
            act(p, "find", "{'item':'" + iron.token().replace("\"", "") + "'}");
            act(p, "ask", "{'item':'x','count':64}");
            act(p, "jobs", "{'id':'x','fetch':false,'store':false}");
            act(p, "rename", "{'id':'" + be(h, WEST).storeId() + "','name':'  Gaston le très grand Porteur '}");
            GarageBlockEntity g = be(h, WEST);
            need(h, g.nickname().equals("Gaston le très g"), "nom : " + g.nickname());
            need(h, panel.takeable(iron) == 0 && panel.room(iron, 64) == 0, "le Panneau prend des objets");
            need(h, inRacks(h, iron) == 500 && p.getInventory().isEmpty() && svc(h).requests(net).isEmpty(), "un objet a bougé");
            // trop loin : plus aucune action
            p.moveTo(p.getX(), p.getY() + 30, p.getZ());
            act(p, "rename", "{'id':'" + g.storeId() + "','name':'Loin'}");
            need(h, !g.nickname().equals("Loin"), "action acceptée de loin");
            TestPlayers.leave(p);
        }).thenSucceed();
    }

    /** Chacun sa moitié d'allée pour ranger ; puis l'un ne fait que livrer. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_zones_and_jobs_are_kept(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer p = open(h, "wh_zones");
        boolean[] worked = {false, false};
        boolean[] second = {false};
        h.onEachTick(() -> {
            if (svc(h).net(hub) == null) {
                return;
            }
            for (int i = 0; i < 2; i++) {
                Porter r = svc(h).porter(be(h, i == 0 ? WEST : EAST).storeId());
                Trip t = r == null ? null : r.trip;
                if (t == null) {
                    continue;
                }
                worked[i] = true;
                need(h, !second[0] || i == 1 || t.kind != Trip.Kind.FETCH, "le Porteur du rangement livre");
                for (Stop s : t.stops) {
                    if (t.kind == Trip.Kind.STORE && svc(h).net(hub).stores.get(s.store()) instanceof RackBlockEntity b) {
                        int x = b.getBlockPos().getX() - h.absolutePos(BlockPos.ZERO).getX();
                        need(h, i == 0 ? x <= 5 : x >= 5, "Porteur " + i + " hors de sa zone : rack " + x);
                    }
                }
            }
        });
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    PanelHandlers.open(p, be(h, PANEL));
                    act(p, "zone", zone(h, WEST, 1, 5, true));
                    act(p, "zone", zone(h, WEST, 5, 5, false));
                    act(p, "zone", zone(h, EAST, 6, 9, true));
                    GarageBlockEntity w = be(h, WEST), e = be(h, EAST);
                    need(h, w.duty().zone().size() == 4 && e.duty().zone().size() == 4, "zones : " + w.duty().zone() + " et " + e.duty().zone());
                    for (Item i : GOODS) {
                        need(h, ItemHandlerHelper.insertItem(hub.input(), new ItemStack(i, 64), false).isEmpty(), "dépôt plein");
                    }
                })
                .thenWaitUntil(() -> {
                    for (Item i : GOODS) {
                        h.assertTrue(inRacks(h, ItemKey.of(new ItemStack(i))) == 64, "rangement en cours");
                    }
                })
                .thenExecute(() -> {
                    need(h, worked[0] && worked[1], "un seul Porteur a rangé");
                    // la page d'accueil du serveur s'est ouverte entre-temps, à la place du Panneau
                    PanelHandlers.open(p, be(h, PANEL));
                    act(p, "zone", "{'id':'" + be(h, EAST).storeId() + "','clear':true}");
                    act(p, "jobs", "{'id':'" + be(h, WEST).storeId() + "','fetch':false,'store':true}");
                    need(h, !WarehouseGameTests.<GarageBlockEntity>be(h, WEST).duty().fetch(), "réglage refusé");
                    second[0] = true;
                    for (Item i : GOODS) {
                        need(h, svc(h).ask(p, hub, ItemKey.of(new ItemStack(i)), 10).count() == 10, "demande refusée");
                    }
                })
                .thenWaitUntil(() -> {
                    for (Item i : GOODS) {
                        h.assertTrue(out(hub, ItemKey.of(new ItemStack(i))) == 10, "livraison en cours");
                    }
                })
                .thenExecute(() -> TestPlayers.leave(p)).thenSucceed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100)
    public static void warehouse_upgrades_stop_at_three_and_travel(GameTestHelper h) {
        h.setBlock(new BlockPos(1, 1, 1), facing(WarehouseContent.GARAGE.get(), Direction.EAST));
        ServerPlayer p = TestPlayers.join(h, "wh_moteur");
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        ItemStack stack = new ItemStack(WarehouseContent.MOTOR.get(), 5);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        GarageBlockEntity g = be(h, new BlockPos(1, 1, 1));
        for (int i = 0; i < 5; i++) {
            InteractionResult r = stack.getItem().onItemUseFirst(stack, new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
            need(h, r.consumesAction(), "clic ignoré");
        }
        need(h, g.level(GarageUpgradeItem.Kind.SPEED) == 3 && stack.getCount() == 2, "niveau " + g.level(GarageUpgradeItem.Kind.SPEED) + ", reste " + stack.getCount());
        g.setNickname("Gaston");
        g.setDuty(g.duty().withJobs(false, true, true).withZone(java.util.Set.of(WarehouseNet.cell(at))));
        var tag = g.asItem().getTagElement("BlockEntityTag");
        need(h, tag != null && !tag.contains("Duty"), "la zone d'ici est partie avec le Garage");
        g.setNickname("");
        g.load(tag);
        need(h, g.level(GarageUpgradeItem.Kind.SPEED) == 3 && g.nickname().equals("Gaston") && g.duty().fetch() && g.duty().zone().isEmpty(), "réglages perdus");
        TestPlayers.leave(p);
        h.succeed();
    }
}
