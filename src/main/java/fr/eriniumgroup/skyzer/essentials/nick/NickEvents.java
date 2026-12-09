package fr.eriniumgroup.skyzer.essentials.nick;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/** Affichage du pseudo, avant Erinium (qui ajoute préfixe et suffixe de rang autour de notre nom). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class NickEvents {

    private NickEvents() {}

    private static Optional<Component> display(ServerPlayer p) {
        return NickService.get(p.server).rawNick(p.getUUID()).flatMap(raw -> NickFormat.parse(raw,
                Perms.get(p, EssentialsPermissions.NICK_COLOR), Perms.get(p, EssentialsPermissions.NICK_FORMAT)).component());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onName(PlayerEvent.NameFormat e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            display(p).ifPresent(e::setDisplayname);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTab(PlayerEvent.TabListNameFormat e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            display(p).ifPresent(e::setDisplayName);
        }
    }
}
