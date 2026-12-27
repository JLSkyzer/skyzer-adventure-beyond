package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.ChipItem;
import fr.eriniumgroup.skyzer.warehouse.remote.Link;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.apache.logging.log4j.LogManager;

import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.cmd;
import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmActions.useBlock;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/**
 * L'Entrepôt, étape 6 (M27) : une puce liée et nommée, la Tablette, un Terminal distant qui reçoit et qui renvoie, et une
 * demande faite pendant que l'Entrepôt dort.
 */
final class WarehouseAwayScenario extends WarehouseCraftScenario {

    private static final BlockPos DESK = new BlockPos(19, 0, WORK + 1), CAMP = new BlockPos(12, 0, 42);
    private static final int AWAY = 1600;
    private static final String GEM = "minecraft:diamond", BONE = "minecraft:bone", CHEST = "minecraft:chest";

    private volatile boolean yes;

    WarehouseAwayScenario() {
        super("entrepot-6");
    }

    private void desk(ServerLevel l, ServerPlayer p) {
        put(l, DESK, facing(WarehouseContent.REGISTRAR.get(), Direction.NORTH));
        this.<WarehouseBlockEntity>tile(l, DESK).setOwner(p);
        // le campement, à trente blocs du hall
        for (int x = -4; x <= 4; x++) {
            for (int z = -3; z <= 4; z++) {
                for (int y = 0; y < 5; y++) {
                    set(l, CAMP.getX() + x, y, CAMP.getZ() + z, Blocks.AIR.defaultBlockState());
                }
                set(l, CAMP.getX() + x, -1, CAMP.getZ() + z, (Math.abs(x) + Math.abs(z) < 5 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState());
            }
        }
        for (int x : new int[] {-2, 2}) {
            for (int y = 0; y < 3; y++) {
                set(l, CAMP.getX() + x, y, CAMP.getZ() - 1, Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
        for (int x = -2; x <= 2; x++) {
            set(l, CAMP.getX() + x, 3, CAMP.getZ() - 1, Blocks.ORANGE_WOOL.defaultBlockState());
            set(l, CAMP.getX() + x, 2, CAMP.getZ() - 2, Blocks.ORANGE_WOOL.defaultBlockState());
        }
        set(l, CAMP.getX() - 3, 0, CAMP.getZ() + 1, Blocks.CAMPFIRE.defaultBlockState());
        set(l, CAMP.getX() + 1, 0, CAMP.getZ(), Blocks.BARREL.defaultBlockState());
        set(l, CAMP.getX() + 2, 0, CAMP.getZ(), Blocks.LANTERN.defaultBlockState());
        put(l, CAMP, facing(WarehouseContent.REMOTE.get(), Direction.SOUTH));
        RemoteBlockEntity r = tile(l, CAMP);
        r.setOwner(p);
        r.setEnergy(RemoteBlockEntity.CAPACITY);
    }

    private boolean ask(Minecraft mc, java.util.function.BiPredicate<ServerLevel, ServerPlayer> q) {
        server(mc, (l, p) -> yes = q.test(l, p));
        return yes;
    }

    private void press(List<FilmStep> s, String what, String css, int ms) {
        faire(s, what, mc -> page(mc, "var b=document.querySelector('" + css + "');if(b){b.click();}"), ms);
    }

    private void find(List<FilmStep> s, String id) {
        faire(s, "Chercher " + id, mc -> page(mc, "var i=document.getElementById('search');i.value='" + name(id) + "';i.dispatchEvent(new Event('input'));"), 1500);
        pick(s, id, 1200);
    }

    private void tablet(List<FilmStep> s, String what) {
        faire(s, "Discussion vidée", mc -> mc.gui.getChat().clearMessages(false), 50);
        souple(s, what, mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND), FilmActions::painted, 15_000, 2500);
    }

    /** Le joueur part ou revient ; le serveur seul le déplace, sinon il refuserait un si grand pas. */
    private void travel(List<FilmStep> s, String what, int x, int ms) {
        faire(s, what, mc -> {
            mc.options.hideGui = false;
            cmd(mc, "gamemode creative");
            cmd(mc, "tp @s " + (base.getX() + x) + " " + (base.getY() + (x > 1000 ? 90 : 1)) + " " + (base.getZ() + 12) + " 180 20");
        }, ms);
        faire(s, "En vol", mc -> mc.player.getAbilities().flying = true, 300);
    }

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 4000);
        faire(s, "Le bureau et le campement", mc -> server(mc, this::desk), 4000);
        faire(s, "Contrôle", mc -> server(mc, (l, p) -> check(l)), 500);
        view(s, "Caméra libre", true, 200);
        move(s, "Le Terminal d'enregistrement", 6000, k -> abs(25 - 4 * k, 3.4 - 1.2 * k, 14 - 3 * k), k -> abs(19.5, .8, 7.5));
        photo(s, "bureau");

        // une puce vierge, liée d'un clic, nommée et colorée
        hold(s, "Une puce", WarehouseContent.CHIP.get(), 2, 600);
        view(s, "Devant", false, 200);
        stand(s, "Devant, posé", 19.5, 10.4, 19.5, .9, 7.5, 1200);
        use(s, "La puce se lie", DESK.getX(), 0, DESK.getZ(), 2500);
        photo(s, "puce");
        faire(s, "Mains vides", mc -> server(mc, (l, p) -> p.getInventory().selected = 8), 200);
        faire(s, "Case vide", mc -> mc.player.getInventory().selected = 8, 500);
        open(s, "Les puces", DESK, 2.9);
        faire(s, "Un nom", mc -> page(mc, "var i=document.querySelector('#chips input');i.focus();i.value='Base';i.blur();"), 1500);
        press(s, "La palette", "#chips .chip", 1200);
        photo(s, "palette");
        press(s, "Violet", "#chips .pal i:nth-child(6)", 1500);
        photo(s, "nommee");
        close(s);

        // la Tablette
        faire(s, "La Tablette", mc -> server(mc, (l, p) -> {
            for (int i = 0; i < 9; i++) {
                p.getInventory().setItem(i, ItemStack.EMPTY);
            }
            RegistrarBlockEntity at = tile(l, DESK);
            Link link = WarehouseService.get(p.server).links().of(at.storeId()).get(0);
            ItemStack chip = new ItemStack(WarehouseContent.CHIP.get());
            ChipItem.write(chip, link);
            p.getInventory().setItem(1, chip);
            p.getInventory().setItem(8, new ItemStack(WarehouseContent.TABLET.get()));
        }), 600);
        view(s, "Dehors", false, 200);
        stand(s, "Devant le campement", 9.5, 48.5, 12.5, 1.2, 42, 1500);
        tablet(s, "La Tablette sans puce");
        photo(s, "tablette-vide");
        press(s, "Mettre la puce", "#away nav button", 2500);
        photo(s, "tablette");
        find(s, CHEST);
        faire(s, "Combien", mc -> page(mc, "var i=document.querySelector('#wish input');i.value='8';i.dispatchEvent(new Event('input'));"), 2000);
        photo(s, "tablette-choix");
        press(s, "Fabriquer de loin", "#wish .seve", 3500);
        photo(s, "tablette-encours");
        close(s);

        // le Terminal distant
        faire(s, "Case vide", mc -> mc.player.getInventory().selected = 5, 200);
        faire(s, "La puce dans le Terminal", mc -> server(mc, (l, p) -> {
            p.getInventory().selected = 5;
            RemoteBlockEntity r = tile(l, CAMP);
            ItemStack chip = new ItemStack(WarehouseContent.CHIP.get());
            ChipItem.write(chip, WarehouseService.get(p.server).links().of(this.<RegistrarBlockEntity>tile(l, DESK).storeId()).get(0));
            r.chip().setStackInSlot(0, chip);
        }), 400);
        move(s, "Le campement", 7000, k -> abs(20 - 6 * k, 3.6 - 1.2 * k, 52 - 5 * k), k -> abs(12.5, 1, 42.5));
        photo(s, "campement");
        open(s, "Le Terminal distant", CAMP, 2.9);
        photo(s, "distant");
        pick(s, GEM, 1200);
        faire(s, "Une pile", mc -> page(mc, "var i=document.querySelector('#ask input');i.value='64';i.dispatchEvent(new Event('input'));"), 1000);
        press(s, "Demander", "#ask .seve, #ask .kit-btn:last-child", 2500);
        photo(s, "distant-demande");
        close(s);
        follow(s, "Un Porteur s'en charge", 1.2, 3, 7.5, mc -> ask(mc, (l, p) -> this.<RegistrarBlockEntity>tile(l, DESK).content().getOrDefault(key(GEM), 0L) > 0 || got(l) >= 64));
        move(s, "Au bureau", 3000, k -> abs(22 - k, 2.4, 11), k -> abs(19.5, .8, 7.5));
        until(s, "Les diamants arrivent", 80, true, mc -> ask(mc, (l, p) -> got(l) >= 64));
        move(s, "Devant l'arche", 4000, k -> abs(15 - 2 * k, 2.2, 47 - k), k -> abs(12.5, .8, 42.5));
        open(s, "Reçus", CAMP, 2.9);
        photo(s, "recus");
        faire(s, "De quoi renvoyer", mc -> server(mc, (l, p) -> {
            for (int i = 0; i < 5; i++) {
                this.<RemoteBlockEntity>tile(l, CAMP).in().setStackInSlot(i, key(BONE).stack(64));
            }
        }), 700);
        photo(s, "renvoi");
        faire(s, "Ils partent", mc -> {}, 3500);
        close(s);
        until(s, "Rangés", 80, true, this::calm);

        // l'Entrepôt dort
        faire(s, "La Tablette en main", mc -> server(mc, (l, p) -> p.getInventory().selected = 8), 200);
        faire(s, "La Tablette en main, client", mc -> mc.player.getInventory().selected = 8, 200);
        travel(s, "Très loin", AWAY, 9000);
        until(s, "Il s'endort", 90, true, mc -> ask(mc, (l, p) -> {
            var links = WarehouseService.get(p.server).links();
            Link link = links.of(ChipItem.id(fr.eriniumgroup.skyzer.warehouse.remote.TabletItem.chip(p.getInventory().getItem(8))) == null ? ItemStack.EMPTY
                    : fr.eriniumgroup.skyzer.warehouse.remote.TabletItem.chip(p.getInventory().getItem(8)));
            return link != null && links.awake(link) == null;
        }));
        tablet(s, "La Tablette, il dort");
        photo(s, "endormi");
        find(s, CHEST);
        press(s, "À son réveil", "#wish .seve", 3000);
        photo(s, "note");
        close(s);
        travel(s, "Retour", 12, 9000);
        view(s, "Caméra libre", true, 200);
        move(s, "Il se réveille", 8000, k -> abs(22 - 10 * k, 4.2, 14), k -> abs(14 - 6 * k, .9, 6));
        photo(s, "reveil");
        until(s, "Le coffre est fait", 90, true, mc -> made(mc, CHEST, 9));
        stand(s, "Le Terminal de dépôt", OUT + 2.2, 10.6, OUT + .5, .6, 7.5, 2500);
        photo(s, "fin");
        faire(s, "Compte", mc -> server(mc, (l, p) -> LogManager.getLogger("skyzer-film").info("[film] énergie restante du Terminal distant : {} (attendu {})",
                this.<RemoteBlockEntity>tile(l, CAMP).energy(), RemoteBlockEntity.CAPACITY - 6 * 50_000)), 500);
    }

    private long got(ServerLevel l) {
        return Bins.count(this.<RemoteBlockEntity>tile(l, CAMP).out(), key(GEM));
    }
}
