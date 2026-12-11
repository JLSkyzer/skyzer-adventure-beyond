package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.space.city.layout.CityAnchors;
import fr.eriniumgroup.skyzer.space.city.quarter.CityState;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentItems;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentSlotKind;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Préparation côté serveur du film lot9 (M17), étapes {@code /skzfilm l9_*}. */
final class Lot9Server {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    private static final int TOP = CityAnchors.TOP_Y;

    private Lot9Server() {}

    static BooleanSupplier step(ServerPlayer dev, String name) {
        return switch (name) {
            case "l9_monde" -> once(() -> monde(dev));
            case "l9_vue_ensemble" -> once(() -> vue(dev, new Vec3(95, 215, 120), new Vec3(0, 90, -30)));
            case "l9_vue_envers" -> once(() -> vue(dev, new Vec3(-120, 150, -110), new Vec3(0, 105, 0)));
            case "l9_vue_palais" -> once(() -> vue(dev, new Vec3(70, 150, 90), new Vec3(0, 105, 0)));
            case "l9_vue_marche" -> once(() -> quartier(dev, CityAnchors.MARKET));
            case "l9_vue_atelier" -> once(() -> quartier(dev, CityAnchors.WORKSHOP));
            case "l9_vue_observatoire" -> once(() -> quartier(dev, CityAnchors.OBSERVATORY));
            case "l9_vue_jardins" -> once(() -> quartier(dev, CityAnchors.GARDENS));
            case "l9_vue_givre" -> once(() -> givre(dev));
            case "l9_vue_pont" -> once(() -> vue(dev, new Vec3(70, 130, -150), new Vec3(0, 100, -200)));
            case "l9_vue_pont2" -> once(() -> vue(dev, new Vec3(14, 112, -40), new Vec3(0, 100, -170)));
            case "l9_pont" -> once(() -> pont(dev));
            // les raies du vide piquent près des bords : leur recul jetterait le joueur du pont pendant la traversée
            case "l9_appuis" -> once(() -> appuis(dev, 1.0));
            case "l9_appuis_fin" -> once(() -> appuis(dev, 0.0));
            case "l9_marche" -> once(() -> aller(dev, Quarter.MARKET));
            case "l9_atelier" -> once(() -> aller(dev, Quarter.WORKSHOP));
            case "l9_observatoire" -> once(() -> aller(dev, Quarter.OBSERVATORY));
            case "l9_jardins" -> once(() -> aller(dev, Quarter.GARDENS));
            case "l9_palais" -> once(() -> aller(dev, Quarter.PALACE));
            case "l9_mobs" -> once(() -> mobs(dev));
            case "l9_nettoyer" -> once(() -> nettoyer(dev));
            case "l9_vide" -> once(() -> {
                dev.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                dev.teleportTo(city(dev), 220.5, 70, -220.5, -45, 20);
            });
            default -> throw new IllegalArgumentException("étape de film inconnue : " + name);
        };
    }

    private static BooleanSupplier once(Runnable r) {
        return () -> {
            r.run();
            return true;
        };
    }

    private static ServerLevel city(ServerPlayer dev) {
        return dev.server.getLevel(SkyzerDimensions.FROZEN_CITY);
    }

    private static ItemStack stack(String id) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)));
    }

    private static void monde(ServerPlayer dev) {
        FilmWorld.calme(dev, 6000);
        dev.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20 * 3600, 0, false, false, false));
        dev.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 3600, 3, false, false, false));
        SpaceEquipment eq = SpaceEquipment.of(dev).orElseThrow(() -> new IllegalStateException("équipement absent"));
        String[] pieces = {"helmet", "chest", "legs", "boots"};
        for (int i = 0; i < 4; i++) {
            eq.items().setStackInSlot(i, stack("skyzer_beyond:fusion_suit_" + pieces[i]));
        }
        eq.items().setStackInSlot(EquipmentSlotKind.MASK.index(), stack("skyzer_beyond:oxygen_mask"));
        eq.items().setStackInSlot(EquipmentSlotKind.HARNESS.index(), stack("skyzer_beyond:oxygen_harness"));
        for (EquipmentSlotKind k : List.of(EquipmentSlotKind.TANK_A, EquipmentSlotKind.TANK_B)) {
            ItemStack tank = stack("skyzer_beyond:oxygen_tank");
            EquipmentItems.fill(tank, 2000);
            eq.items().setStackInSlot(k.index(), tank);
        }
        eq.markChanged();
        CityState state = CityState.get(dev.server);
        for (Quarter q : Quarter.values()) {
            if (!state.placed(q)) {
                LOG.warn("[film] CONSTAT quartier non posé au démarrage : {}", q.id());
            }
        }
        ServerLevel city = city(dev);
        city.getChunk(0, 0);
        dev.teleportTo(city, 0.5, 180, 90.5, 180, 25);
    }

    private static void vue(ServerPlayer dev, Vec3 pos, Vec3 cible) {
        FilmWorld.camera(dev, city(dev), pos, cible);
    }

    /** Îles de givre à l'est de l'Atelier ; générées avant d'y poser la caméra, sinon le plan ne montre que le ciel. */
    private static void givre(ServerPlayer dev) {
        ServerLevel city = city(dev);
        for (int cx = 28; cx <= 41; cx++) {
            for (int cz = 6; cz <= 19; cz++) {
                city.getChunk(cx, cz);
            }
        }
        vue(dev, new Vec3(470, 180, 100), new Vec3(575, 95, 225));
    }

    private static void quartier(ServerPlayer dev, CityAnchors a) {
        vue(dev, new Vec3(a.x() + 52, TOP + 42, a.z() + 58), new Vec3(a.x(), TOP + 2, a.z()));
    }

    private static void appuis(ServerPlayer dev, double resistance) {
        dev.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(resistance);
    }

    private static void pont(ServerPlayer dev) {
        dev.getInventory().clearContent();
        dev.getInventory().setItem(0, new ItemStack(SkyzerMaterials.REFINED_FUSIONITE.get(), 4));
        dev.inventoryMenu.broadcastChanges();
    }

    /** Pose le joueur sur l'île du quartier, près de son centre ; le scénario s'approche ensuite du phare. */
    private static void aller(ServerPlayer dev, Quarter q) {
        ServerLevel city = city(dev);
        int x = q.anchor().x(), z = q.anchor().z();
        city.getChunk(x >> 4, z >> 4);
        dev.teleportTo(city, x + 0.5, TOP + 30, z + 20.5, 180, 40);
        LOG.info("[film] quartier {} : posé {}", q.id(), CityState.get(dev.server).placed(q));
    }

    private static void mobs(ServerPlayer dev) {
        ServerLevel level = dev.serverLevel();
        Vec3 devant = Vec3.directionFromRotation(0, dev.getYRot());
        Vec3 cote = Vec3.directionFromRotation(0, dev.getYRot() + 90);
        String[] kinds = {"crystal_grazer", "echo", "void_ray", "elite_sentinel", "frost_warden"};
        for (int i = 0; i < kinds.length; i++) {
            Vec3 at = dev.position().add(devant.scale(7)).add(cote.scale(3.6 * (i - 2)));
            double y = dev.getY() + (kinds[i].equals("void_ray") ? 1.2 : 0);
            Entity e = FilmWorld.poser(level, "skyzer_beyond:" + kinds[i], at.x, y, at.z, dev.getYRot() + 180, false);
            e.setNoGravity(true);
            if (e instanceof Mob m) {
                m.setNoAi(true); // sans IA ni pesanteur, sinon la Sentinelle dérive et le gros plan filme le ciel
            }
        }
    }

    private static void nettoyer(ServerPlayer dev) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : dev.serverLevel().getAllEntities()) {
            if (ForgeRegistries.ENTITY_TYPES.getKey(e.getType()).getNamespace().equals("skyzer_beyond")) {
                out.add(e);
            }
        }
        out.forEach(Entity::discard);
    }
}
