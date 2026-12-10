package fr.eriniumgroup.skyzer.dev;

import earth.terrarium.adastra.common.entities.vehicles.Lander;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import earth.terrarium.adastra.common.registry.ModFluids;
import earth.terrarium.botarium.common.fluid.base.FluidHolder;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentItems;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentSlotKind;
import fr.eriniumgroup.skyzer.space.equipment.PropulsorModuleItem;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Préparation côté serveur du film lot8 (M16), étapes {@code /skzfilm l8_*}. */
final class Lot8Server {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");

    private static StructureStart derniere;
    private static BlockPos base = BlockPos.ZERO;

    private Lot8Server() {}

    static BooleanSupplier step(ServerPlayer dev, String name) {
        return switch (name) {
            case "l8_monde" -> once(() -> monde(dev));
            case "l8_equiper" -> once(() -> equiper(dev));
            case "l8_haut" -> once(() -> haut(dev, 60));
            case "l8_tres_haut" -> once(() -> haut(dev, 100));
            case "l8_propulseur" -> once(() -> module(dev, "propulsor_module"));
            case "l8_fusion" -> once(() -> fusion(dev));
            case "l8_pas_de_tir" -> once(() -> pasDeTir(dev));
            case "l8_carburant" -> once(() -> carburant(dev));
            case "l8_lune" -> once(() -> lune(dev));
            case "l8_vide" -> once(() -> oxygene(dev, false));
            case "l8_plein" -> once(() -> oxygene(dev, true));
            case "l8_faune" -> once(() -> faune(dev));
            case "l8_nuit" -> once(() -> nuit(dev));
            case "l8_jour" -> once(() -> jour(dev));
            case "l8_avantposte" -> once(() -> structure(dev, "moon_outpost", 1));
            case "l8_epave" -> once(() -> structure(dev, "moon_messenger_wreck", 1));
            case "l8_autre" -> once(() -> {
                if (derniere != null) {
                    FilmWorld.survol(dev, dev.serverLevel(), derniere.getBoundingBox(), -1, -1, 0.7);
                }
            });
            case "l8_relief" -> once(() -> relief(dev));
            case "l8_sol" -> once(() -> auSol(dev));
            case "l8_meteores" -> once(() -> {
                auSol(dev);
                dev.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false, false));
            });
            case "l8_rodeur" -> once(() -> rodeur(dev));
            case "l8_cratere" -> once(() -> cratere(dev));
            default -> throw new IllegalArgumentException("étape de film inconnue : " + name);
        };
    }

    private static BooleanSupplier once(Runnable r) {
        return () -> {
            r.run();
            return true;
        };
    }

    private static void monde(ServerPlayer dev) {
        FilmWorld.calme(dev, 6000);
        dev.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20 * 3600, 0, false, false, false));
    }

    private static ItemStack stack(String id) {
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (item == null || item == Items.AIR) {
            throw new IllegalStateException("objet inconnu : " + id);
        }
        return new ItemStack(item);
    }

    private static ItemStack reservoir(long mb) {
        ItemStack tank = stack("skyzer_beyond:oxygen_tank");
        EquipmentItems.fill(tank, mb);
        return tank;
    }

    /** Netherite sur le dos, combinaison et équipement spatial dans l'inventaire : c'est le joueur qui les range. */
    private static void equiper(ServerPlayer dev) {
        dev.getInventory().clearContent();
        dev.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        dev.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        dev.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        dev.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        List<ItemStack> objets = List.of(stack("ad_astra:space_helmet"), stack("ad_astra:space_suit"),
                stack("ad_astra:space_pants"), stack("ad_astra:space_boots"), stack("skyzer_beyond:oxygen_mask"),
                stack("skyzer_beyond:oxygen_harness"), reservoir(2000), reservoir(1000),
                stack("skyzer_beyond:parachute_module"), stack("skyzer_beyond:thermal_padding_module"));
        for (int i = 0; i < objets.size(); i++) {
            dev.getInventory().setItem(9 + i, objets.get(i));
        }
        dev.inventoryMenu.broadcastChanges();
        base = dev.blockPosition();
    }

    private static SpaceEquipment equipement(ServerPlayer dev) {
        return SpaceEquipment.of(dev).orElseThrow(() -> new IllegalStateException("équipement spatial absent"));
    }

    private static void haut(ServerPlayer dev, int blocs) {
        dev.teleportTo(dev.serverLevel(), dev.getX(), base.getY() + blocs, dev.getZ(), dev.getYRot(), 20);
        dev.fallDistance = 0;
    }

    /** Remplace le premier module (parachute) par un autre, chargé. */
    private static void module(ServerPlayer dev, String id) {
        ItemStack m = stack("skyzer_beyond:" + id);
        if (m.getItem() instanceof PropulsorModuleItem) {
            PropulsorModuleItem.setEnergy(m, PropulsorModuleItem.capacity());
        }
        SpaceEquipment eq = equipement(dev);
        for (EquipmentSlotKind k : List.of(EquipmentSlotKind.MODULE_1, EquipmentSlotKind.MODULE_2,
                EquipmentSlotKind.MODULE_3)) {
            eq.items().setStackInSlot(k.index(), ItemStack.EMPTY);
        }
        eq.items().setStackInSlot(EquipmentSlotKind.MODULE_1.index(), m);
        eq.markChanged();
    }

    private static void fusion(ServerPlayer dev) {
        SpaceEquipment eq = equipement(dev);
        String[] pieces = {"helmet", "chest", "legs", "boots"};
        for (int i = 0; i < 4; i++) {
            eq.items().setStackInSlot(i, stack("skyzer_beyond:fusion_suit_" + pieces[i]));
        }
        for (EquipmentSlotKind k : List.of(EquipmentSlotKind.MODULE_1, EquipmentSlotKind.MODULE_2,
                EquipmentSlotKind.MODULE_3)) {
            eq.items().setStackInSlot(k.index(), ItemStack.EMPTY);
        }
        eq.markChanged();
    }

    /** Le pas de tir et la fusée sont en main : le joueur les pose lui-même. */
    private static void pasDeTir(ServerPlayer dev) {
        dev.getInventory().clearContent();
        dev.getInventory().setItem(0, stack("ad_astra:launch_pad"));
        dev.getInventory().setItem(1, stack("skyzer_beyond:tier_5_rocket"));
        dev.inventoryMenu.broadcastChanges();
    }

    private static void carburant(ServerPlayer dev) {
        List<Rocket> fusees = dev.serverLevel().getEntitiesOfClass(Rocket.class, dev.getBoundingBox().inflate(16));
        if (fusees.isEmpty()) {
            LOG.warn("[film] CONSTAT aucune fusée à remplir");
            return;
        }
        long in = fusees.get(0).fluidContainer()
                .insertFluid(FluidHolder.ofMillibuckets(ModFluids.CRYO_FUEL.get(), 16_000), false);
        LOG.info("[film] cryo-carburant versé : {} unités, assez : {}", in, fusees.get(0).hasEnoughFuel());
    }

    /** Secours si la fusée n'a pas mené le joueur sur la Lune. */
    private static void lune(ServerPlayer dev) {
        if (dev.level().dimension() == SkyzerDimensions.SKYZER_MOON) {
            // un atterrisseur resté en l'air finirait par s'écraser et exploser sur le joueur
            dev.serverLevel().getEntitiesOfClass(Lander.class, dev.getBoundingBox().inflate(700))
                    .forEach(Entity::discard);
            if (dev.getY() > 150) {
                LOG.warn("[film] CONSTAT atterrisseur pas posé : joueur ramené au sol par le film");
                int sol = dev.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, dev.getBlockX(), dev.getBlockZ());
                dev.teleportTo(dev.getX(), sol, dev.getZ());
                dev.fallDistance = 0;
            }
            return;
        }
        LOG.warn("[film] CONSTAT la fusée n'a pas mené sur la Lune : téléportation du film");
        dev.stopRiding();
        ServerLevel moon = dev.server.getLevel(SkyzerDimensions.SKYZER_MOON);
        moon.getChunk(0, 0);
        int y = moon.getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8);
        dev.teleportTo(moon, 8.5, y, 8.5, 0, 0);
        dev.fallDistance = 0; // la hauteur accumulée avant le saut de dimension le tuait à l'arrivée
    }

    private static void oxygene(ServerPlayer dev, boolean plein) {
        SpaceEquipment eq = equipement(dev);
        for (EquipmentSlotKind k : List.of(EquipmentSlotKind.TANK_A, EquipmentSlotKind.TANK_B)) {
            ItemStack tank = eq.get(k);
            if (plein) {
                EquipmentItems.fill(tank, 2000);
            } else {
                EquipmentItems.drain(tank, 100_000);
            }
        }
        eq.markChanged();
        dev.setHealth(dev.getMaxHealth());
    }

    private static void faune(ServerPlayer dev) {
        ServerLevel level = dev.serverLevel();
        Vec3 devant = Vec3.directionFromRotation(0, dev.getYRot());
        Vec3 cote = Vec3.directionFromRotation(0, dev.getYRot() + 90);
        String[] kinds = {"regolith_grazer", "crater_skimmer"};
        for (int i = 0; i < kinds.length; i++) {
            Vec3 at = dev.position().add(devant.scale(5)).add(cote.scale(3.0 * (i - 0.5)));
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
            FilmWorld.poser(level, "skyzer_beyond:" + kinds[i], at.x, y, at.z, dev.getYRot() + 180, false);
        }
    }

    private static void nuit(ServerPlayer dev) {
        dev.server.overworld().setDayTime(18000);
        dev.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 900, 0, false, false, false));
    }

    private static void jour(ServerPlayer dev) {
        dev.server.overworld().setDayTime(6000);
        dev.removeEffect(MobEffects.NIGHT_VISION);
        List<Entity> out = new ArrayList<>();
        for (Entity e : dev.serverLevel().getAllEntities()) {
            var key = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
            if (key.getNamespace().equals("skyzer_beyond") && !key.getPath().contains("rocket")) {
                out.add(e);
            }
        }
        out.forEach(Entity::discard);
    }

    private static void structure(ServerPlayer dev, String path, int sens) {
        ServerLevel level = dev.serverLevel();
        derniere = FilmWorld.trouver(level, path, dev.blockPosition());
        if (derniere != null) {
            FilmWorld.survol(dev, level, derniere.getBoundingBox(), sens, sens, 1.0);
        }
    }

    private static void relief(ServerPlayer dev) {
        Vec3 p = new Vec3(400, 150, 400);
        FilmWorld.camera(dev, dev.serverLevel(), p, new Vec3(470, 60, 470));
    }

    private static void auSol(ServerPlayer dev) {
        ServerLevel level = dev.serverLevel();
        int x = dev.getBlockX(), z = dev.getBlockZ();
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        dev.teleportTo(level, x + 0.5, y, z + 0.5, dev.getYRot(), -10);
    }

    private static void rodeur(ServerPlayer dev) {
        ServerLevel level = dev.serverLevel();
        Vec3 at = dev.position().add(Vec3.directionFromRotation(0, dev.getYRot()).scale(5));
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
        FilmWorld.poser(level, "skyzer_beyond:umbral_stalker", at.x, y, at.z, dev.getYRot() + 180, false);
    }

    private static void cratere(ServerPlayer dev) {
        ServerLevel level = dev.serverLevel();
        BlockPos o = dev.blockPosition(), trouve = null;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-40, -16, -40), o.offset(40, 12, 40))) {
            if (level.hasChunkAt(p) && level.getBlockState(p).is(SpaceContent.FUSIONITE_METEORITE.get())
                    && (trouve == null || p.distSqr(o) < trouve.distSqr(o))) {
                trouve = p.immutable();
            }
        }
        if (trouve == null) {
            LOG.warn("[film] CONSTAT aucune météorite posée autour de {}", o);
            return;
        }
        LOG.info("[film] météorite en {}", trouve);
        Vec3 cible = Vec3.atCenterOf(trouve);
        FilmWorld.camera(dev, level, cible.add(1.5, 9, 1.5), cible); // presque à la verticale : le bord du cratère cachait la Fusionite
    }
}
