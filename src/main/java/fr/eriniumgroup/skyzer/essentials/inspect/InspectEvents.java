package fr.eriniumgroup.skyzer.essentials.inspect;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Réapplique god, vol et invisibilité à la connexion, à la réapparition et au changement de dimension. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class InspectEvents {

    private InspectEvents() {}

    public static void reapply(ServerPlayer p) {
        FlagsData f = FlagsData.get(p.server);
        if (f.has(FlagsData.Flag.GOD, p.getUUID())) {
            p.getAbilities().invulnerable = true;
        }
        if (f.has(FlagsData.Flag.FLY, p.getUUID()) && !p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = true;
        }
        p.onUpdateAbilities();
    }

    public static boolean canSeeHidden(ServerPlayer viewer) {
        return Perms.isStaff(viewer) || Perms.get(viewer, EssentialsPermissions.VANISH_SEE);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        reapply(p);
        FlagsData.get(p.server);
        // L'arrivant ne doit pas voir les invisibles dans la liste TAB, et les autres ne voient pas l'arrivant invisible.
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o != p && Hidden.isHidden(o) && !canSeeHidden(p)) {
                p.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(o.getUUID())));
            }
            if (o != p && Hidden.isHidden(p) && !canSeeHidden(o)) {
                o.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(p.getUUID())));
            }
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            reapply(p);
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            reapply(p);
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && FlagsData.get(p.server).has(FlagsData.Flag.GOD, p.getUUID())) {
            e.setCanceled(true);
        }
    }

    @SuppressWarnings("unused")
    private static void unused(Player p) {}
}
