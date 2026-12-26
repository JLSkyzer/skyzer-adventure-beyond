package fr.eriniumgroup.skyzer.gametest;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/** Tirs de TaCZ pour les essais joués dans le pack : la vraie arme, par la vraie porte d'entrée du mod. */
public final class TaczGuns {

    private TaczGuns() {}

    /** Le joueur tire une fois, dans la direction donnée ; lève une exception si l'arme n'est pas partie. */
    public static void shoot(ServerPlayer p, String gun, float pitch, float yaw) {
        Class<?> mode = Reflect.type("com.tacz.guns.api.item.gun.FireMode");
        Object builder = Reflect.call(Reflect.type("com.tacz.guns.api.item.builder.GunItemBuilder"), "create");
        Reflect.call(builder, "setId", new ResourceLocation("tacz", gun));
        Reflect.call(builder, "setAmmoCount", 1);
        Reflect.call(builder, "setAmmoInBarrel", true);
        Reflect.call(builder, "setFireMode", Reflect.get(mode, "SEMI"));
        p.setItemInHand(InteractionHand.MAIN_HAND, (ItemStack) Reflect.call(builder, "build"));
        p.setYRot(yaw);
        p.setXRot(pitch);
        // IGunOperator est greffé sur LivingEntity : ses méthodes se trouvent par l'interface
        Class<?> operator = Reflect.type("com.tacz.guns.api.entity.IGunOperator");
        Reflect.on(operator, p, "initialData");
        Reflect.on(operator, p, "draw", (Supplier<ItemStack>) p::getMainHandItem);
        Object data = Reflect.on(operator, p, "getDataHolder");
        // l'arme est sortie depuis longtemps
        Reflect.set(data, "drawTimestamp", (long) Reflect.get(data, "drawTimestamp") - 60_000);
        Supplier<Float> x = () -> pitch, y = () -> yaw;
        Object result = Reflect.on(operator, p, "shoot", x, y);
        if (!"SUCCESS".equals(String.valueOf(result))) {
            throw new IllegalStateException("TaCZ : tir refusé, " + result);
        }
    }
}
