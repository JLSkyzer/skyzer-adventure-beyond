package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.SoundType;
import net.minecraftforge.common.util.ForgeSoundType;
import net.minecraftforge.registries.RegistryObject;

/** Bruits de l'Entrepôt, tous fabriqués par {@code tools/son/entrepot.py}. Leurs volumes sont dans {@code sounds.json}. */
public final class WarehouseSounds {

    public static final String PREFIX = "warehouse.", ALERTS = PREFIX + "alert.";

    public static final RegistryObject<SoundEvent> ROLL = sound("porter.roll"), JOINT = sound("porter.joint"), MOTOR = sound("porter.motor"),
            NOTCH = sound("porter.notch"), ARM_OUT = sound("porter.arm_out"), ARM_IN = sound("porter.arm_in"), GRAB = sound("porter.grab"),
            DROP = sound("porter.drop"), GREET = sound("porter.greet"), WAIT = sound("porter.wait");
    public static final RegistryObject<SoundEvent> PLACE = sound("block.place"), BREAK = sound("block.break"), STEP = sound("block.step"),
            HIT = sound("block.hit"), RACK_IN = sound("rack.in"), RACK_OUT = sound("rack.out"), LINK = sound("cable.link"),
            GARAGE_START = sound("garage.start"), GARAGE_STOP = sound("garage.stop"), DENIED = sound("denied"), ORDER = sound("order");
    public static final RegistryObject<SoundEvent> READY = sound("alert.ready"), BLOCKED = sound("alert.blocked");
    /** Prêts pour les jalons suivants (M23 à M28) : panneau, monte-charge, porte, presse, cuve, cartes, Vigie, distance. */
    public static final RegistryObject<SoundEvent> LOCATE = sound("locate"), LIFT = sound("lift"), DOOR = sound("door"), PRESS = sound("press"),
            CRAFT = sound("craft"), FLUID = sound("fluid"), SCAN = sound("scan"), SIGNAL_ON = sound("signal.on"), SIGNAL_OFF = sound("signal.off"),
            TELEPORT = sound("teleport"), COIN = sound("coin");

    public static final SoundType BLOCK = new ForgeSoundType(1F, 1F, BREAK, STEP, PLACE, HIT, STEP);
    public static final SoundType CABLE = new ForgeSoundType(1F, 1.1F, BREAK, STEP, LINK, HIT, STEP);

    private WarehouseSounds() {}

    static void init() {}

    private static RegistryObject<SoundEvent> sound(String name) {
        String id = PREFIX + name;
        return ModRegistries.SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(SkyzerBeyond.id(id)));
    }
}
