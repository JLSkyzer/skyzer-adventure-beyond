package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraft.server.level.ServerLevel;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** Menu de la Station d'automatisation : ce qui entre à gauche, ce qui sort à droite, en images. */
public final class AutomationMenu extends GhostMenu {

    public static final String SCREEN = "warehouse_automation";

    /** Bloc de la machine de cette carte ; vide pour la grille 3 × 3. Choisi par le serveur parmi celles de l'Entrepôt. */
    public String machine = "";

    public AutomationMenu(int id, Inventory inv, BlockPos pos) {
        super(WarehouseContent.AUTOMATION_MENU.get(), id, inv, pos, new int[]{8, 114}, true);
    }

    /** La carte dessinée ; {@code null} si elle ne veut rien dire. En grille, le résultat est toujours celui de la recette. */
    @Nullable
    public Card<ItemKey> card(Level level) {
        if (machine.isEmpty()) {
            return Cards.table(level, IntStream.range(0, Card.GRID).mapToObj(this::ghost).toList());
        }
        if (machine.equals(Card.SMART)) {
            ItemKey k = ghost(Card.GRID);
            return k == null ? null : new Card<>(machine, List.of(), List.of(new Card.Part<>(k, 1)));
        }
        Card<ItemKey> c = new Card<>(machine, parts(0), parts(Card.GRID));
        return !c.valid(Cards.MAX_COUNT) ? null : level instanceof ServerLevel l ? WarehouseService.get(l.getServer()).plans().known(c) : c;
    }

    /** Carte intelligente : une seule image compte, où qu'on clique. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player p) {
        boolean one = machine.equals(Card.SMART) && slot >= 0 && slot < ghosts.getSlots();
        super.clicked(one ? Card.GRID : slot, button, type, p);
        if (one && count(Card.GRID) > 1) {
            setGhost(Card.GRID, ghost(Card.GRID).stack(1));
        }
    }

    private List<Card.Part<ItemKey>> parts(int from) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (int i = from; i < from + Card.GRID; i++) {
            if (ghost(i) != null) {
                m.merge(ghost(i), (long) count(i), Long::sum);
            }
        }
        List<Card.Part<ItemKey>> out = new ArrayList<>();
        m.forEach((k, n) -> out.add(new Card.Part<>(k, n)));
        return out;
    }

    /** Redessine une carte écrite. */
    public void show(Card<ItemKey> c) {
        clearGhosts();
        machine = Machines.cold(c.machine());
        for (int i = 0; i < c.inputs().size(); i++) {
            if (c.inputs().get(i) != null) {
                setGhost(i, c.inputs().get(i).key().stack(c.inputs().get(i).count()));
            }
        }
        for (int i = 0; i < c.outputs().size(); i++) {
            setGhost(Card.GRID + i, c.outputs().get(i).key().stack(c.outputs().get(i).count()));
        }
    }

    @Override
    protected boolean mine(WarehouseBlockEntity be) {
        return be instanceof AutomationBlockEntity;
    }

    @Override
    public String webScreen() {
        return SCREEN;
    }

    @Override
    public List<WebSlotZone> zones() {
        return List.of(new WebSlotZone("in", 7, GRID_Y - 1, 3, 3), new WebSlotZone("out", 113, GRID_Y - 1, 3, 3),
                new WebSlotZone("inventory", 7, INV_Y - 1, 9, 3), new WebSlotZone("hotbar", 7, INV_Y + 57, 9, 1));
    }
}
