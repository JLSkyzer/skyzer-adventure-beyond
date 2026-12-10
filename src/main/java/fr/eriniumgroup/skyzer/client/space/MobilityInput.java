package fr.eriniumgroup.skyzer.client.space;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceConfig;
import fr.eriniumgroup.skyzer.space.SpaceNetwork;
import fr.eriniumgroup.skyzer.space.equipment.MobilityRules;
import fr.eriniumgroup.skyzer.space.equipment.MobilityServer;
import fr.eriniumgroup.skyzer.space.equipment.ModuleKind;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Touche de saut en l'air : maintenue, poussée (module) ou vol plané (Fusion) ; pressée, saut propulsé (Fusion).
 * Le mouvement n'est appliqué que sur les drapeaux renvoyés par le serveur.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class MobilityInput {

    private static boolean wasDown;
    private static int held;
    private static byte holding;

    private MobilityInput() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (e.phase != TickEvent.Phase.END || p == null || mc.isPaused()) {
            return;
        }
        SpaceEquipment eq = Space.clientActive ? SpaceEquipment.of(p).orElse(null) : null;
        if (eq == null) {
            holding = 0;
            return;
        }
        boolean down = mc.screen == null && mc.options.keyJump.isDown();
        boolean air = !p.onGround() && !p.isPassenger() && !p.isInWater() && !p.getAbilities().flying
                && !p.isSpectator();
        boolean fusion = eq.fullSuit(Space.FUSION_SUIT);
        held = down && air ? held + 1 : 0;
        if (down && !wasDown && air && fusion) {
            send(MobilityServer.BOOST);
        }
        wasDown = down;
        byte wanted = 0;
        if (held > 4) {
            wanted = eq.hasModule(ModuleKind.PROPULSOR) ? MobilityServer.THRUST_ON
                    : fusion && p.getDeltaMovement().y < 0 ? MobilityServer.GLIDE_ON : 0;
        }
        if (wanted != holding && !(wanted == 0 && holding == MobilityServer.GLIDE_ON && held > 0)) {
            if (holding != 0) {
                send(holding == MobilityServer.THRUST_ON ? MobilityServer.THRUST_OFF : MobilityServer.GLIDE_OFF);
            }
            if (wanted != 0) {
                send(wanted);
            }
            holding = wanted;
        }
        move(p);
    }

    private static void move(LocalPlayer p) {
        ClientEquipmentCache.Entry entry = ClientEquipmentCache.get(p.getId());
        if (entry == null || p.onGround()) {
            return;
        }
        Vec3 v = p.getDeltaMovement();
        if ((entry.flags() & MobilityServer.FLAG_THRUST) != 0 && holding == MobilityServer.THRUST_ON) {
            double[] h = MobilityRules.capHorizontal(v.x, v.z, SpaceConfig.PROPULSOR_HORIZONTAL.get());
            p.setDeltaMovement(h[0], Math.min(v.y + 0.12, SpaceConfig.PROPULSOR_VERTICAL.get()), h[1]);
        } else if ((entry.flags() & MobilityServer.FLAG_GLIDE) != 0 && holding == MobilityServer.GLIDE_ON) {
            double[] h = MobilityRules.capHorizontal(v.x * 1.08, v.z * 1.08, SpaceConfig.GLIDE_MAX.get());
            p.setDeltaMovement(h[0], MobilityRules.clampFall(v.y, SpaceConfig.GLIDE_FALL.get()), h[1]);
        } else if ((entry.flags() & MobilityServer.FLAG_PARACHUTE) != 0) {
            p.setDeltaMovement(v.x, MobilityRules.clampFall(v.y, SpaceConfig.PARACHUTE_FALL_SPEED.get()), v.z);
        }
    }

    private static void send(byte action) {
        SpaceNetwork.REGISTRAR.sendToServer(new SpaceNetwork.C2SMobility(action));
    }
}
