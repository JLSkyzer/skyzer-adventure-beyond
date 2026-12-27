package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** Menu de la Station de craft : neuf images, puis les poches. */
public final class StationMenu extends GhostMenu {

    public static final String SCREEN = "warehouse_craft";

    public StationMenu(int id, Inventory inv, BlockPos pos) {
        super(WarehouseContent.STATION_MENU.get(), id, inv, pos, new int[]{26}, false);
    }

    @Override
    protected boolean mine(WarehouseBlockEntity be) {
        return be instanceof CraftStationBlockEntity;
    }

    @Override
    public String webScreen() {
        return SCREEN;
    }

    @Override
    public List<WebSlotZone> zones() {
        return List.of(new WebSlotZone("grid", 25, GRID_Y - 1, 3, 3), new WebSlotZone("inventory", 7, INV_Y - 1, 9, 3), new WebSlotZone("hotbar", 7, INV_Y + 57, 9, 1));
    }
}
