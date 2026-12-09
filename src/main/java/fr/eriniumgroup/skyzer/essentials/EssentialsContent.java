package fr.eriniumgroup.skyzer.essentials;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.essentials.util.TrashMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

/** Contenu enregistré par essentials. */
public final class EssentialsContent {

    public static final RegistryObject<MenuType<TrashMenu>> TRASH_MENU = ModRegistries.MENUS.register("trash",
            () -> IForgeMenuType.create((id, inv, buf) -> new TrashMenu(id, inv)));

    public static final RegistryObject<MenuType<fr.eriniumgroup.skyzer.essentials.inspect.InvseeMenu>> INVSEE_MENU = ModRegistries.MENUS.register("invsee",
            () -> IForgeMenuType.create((id, inv, buf) -> new fr.eriniumgroup.skyzer.essentials.inspect.InvseeMenu(id, inv, null, buf.readBoolean())));

    private EssentialsContent() {}

    public static void init() {}
}
