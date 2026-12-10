package fr.eriniumgroup.skyzer.space.equipment;

import earth.terrarium.adastra.api.systems.OxygenApi;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceConfig;
import fr.eriniumgroup.skyzer.space.suit.FusionSuitItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Respiration, recharge, réserve de Fusion, modules et synchronisation, une fois par tick et par joueur. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SpaceEquipmentTicker {

    private SpaceEquipmentTicker() {}

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !Space.active(p.level())) {
            return;
        }
        SpaceEquipment eq = SpaceEquipment.of(p).orElse(null);
        if (eq == null) {
            return;
        }
        if (p.isAlive() && !p.isCreative() && !p.isSpectator()) {
            long time = p.level().getGameTime();
            boolean tank = !eq.get(EquipmentSlotKind.TANK_A).isEmpty() || !eq.get(EquipmentSlotKind.TANK_B).isEmpty();
            if (tank && EquipmentRules.consumesThisTick(time, SpaceConfig.OXYGEN_INTERVAL.get())) {
                breathe(p, eq, OxygenApi.API.hasOxygen(p), time);
            } else if (tank && p.isEyeInFluid(FluidTags.WATER) && p.getAirSupply() < p.getMaxAirSupply()
                    && EquipmentRules.canBreathe(eq.oxygenState(Space.SUITS))) {
                p.setAirSupply(p.getMaxAirSupply());
            }
            if (tank && p.tickCount % 20 == 0) {
                recharge(p, eq);
            }
            MobilityServer.tick(p, eq);
        } else {
            MobilityServer.stop(eq);
        }
        EquipmentSync.tick(p, eq);
    }

    public static void breathe(ServerPlayer p, SpaceEquipment eq, boolean environmentHasOxygen, long gameTime) {
        boolean underwater = p.isEyeInFluid(FluidTags.WATER);
        if (environmentHasOxygen && !underwater) {
            return;
        }
        EquipmentRules.OxygenState state = eq.oxygenState(Space.SUITS);
        if (!EquipmentRules.canBreathe(state)) {
            return;
        }
        if (underwater) {
            p.setAirSupply(p.getMaxAirSupply());
        }
        if (EquipmentRules.consumesThisTick(gameTime, SpaceConfig.OXYGEN_INTERVAL.get())) {
            int tank = EquipmentRules.drawIndex(state.tankA(), state.tankB());
            ItemStack stack = eq.get(tank == 0 ? EquipmentSlotKind.TANK_A : EquipmentSlotKind.TANK_B);
            EquipmentItems.drain(stack, 1);
            if (EquipmentItems.oxygen(stack) % 20 == 0) {
                eq.markChanged(); // le HUD du joueur suit par paliers de 20 mB, sans un envoi par millibucket
            }
        }
    }

    /** Une fois par seconde : zone alimentée par un distributeur, puis réserve de la combinaison de Fusion. */
    public static void recharge(ServerPlayer p, SpaceEquipment eq) {
        ItemStack a = eq.get(EquipmentSlotKind.TANK_A);
        ItemStack b = eq.get(EquipmentSlotKind.TANK_B);
        if (!OxygenApi.API.hasOxygen(p.level()) && OxygenApi.API.hasOxygen(p.level(), p.blockPosition())) {
            int rate = SpaceConfig.DISTRIBUTOR_RECHARGE.get();
            if (EquipmentItems.fill(a, rate) + EquipmentItems.fill(b, rate) > 0) {
                eq.markChanged();
            }
        }
        if (!eq.fullSuit(Space.FUSION_SUIT)) {
            return;
        }
        ItemStack chest = eq.get(EquipmentSlotKind.CHEST);
        long reserve = FusionSuitItem.reserve(chest);
        for (ItemStack tank : new ItemStack[] {a, b}) {
            long move = EquipmentRules.transfer(reserve, EquipmentItems.oxygen(tank), EquipmentItems.capacity(tank),
                    SpaceConfig.FUSION_TRANSFER.get());
            if (move > 0) {
                FusionSuitItem.drainReserve(chest, EquipmentItems.fill(tank, move));
                eq.markChanged();
                return;
            }
        }
    }
}
