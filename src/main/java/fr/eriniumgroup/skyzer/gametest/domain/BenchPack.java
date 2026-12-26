package fr.eriniumgroup.skyzer.gametest.domain;

import fr.eriniumgroup.skyzer.gametest.Reflect;
import fr.eriniumgroup.skyzer.gametest.TaczGuns;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Mods du pack absents de l'environnement de développement (E5.3). Vide hors du pack. */
final class BenchPack {

    private static final Predicate<BenchSite> ROW_BROKEN = s -> !s.is(-3, 0, 0, Blocks.DIRT);

    private BenchPack() {}

    static List<BenchCase> cases() {
        List<BenchCase> l = new ArrayList<>();
        add(l, "tacz", BenchPack::tacz);
        add(l, "constructionwand", BenchPack::constructionWand);
        add(l, "buildinggadgets2", BenchPack::gadgets);
        add(l, "ftbultimine", BenchPack::ultimine);
        add(l, "apotheosis", BenchPack::apotheosis);
        add(l, "mekanism", BenchPack::miner);
        add(l, "createbigcannons", BenchPack::shell);
        add(l, "securitycraft", BenchPack::mine);
        add(l, "supplementaries", BenchPack::lumisene);
        add(l, "born_in_chaos_v1", BenchPack::chaos);
        add(l, "oc2r", BenchPack::robot);
        add(l, "mts", BenchPack::vehicle);
        return l;
    }

    private static void add(List<BenchCase> l, String mod, java.util.function.Consumer<List<BenchCase>> cases) {
        if (ModList.get().isLoaded(mod)) {
            cases.accept(l);
        }
    }

    private static Item item(String id) {
        Item i = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (i == null || i == Items.AIR) {
            throw new IllegalStateException("objet absent : " + id);
        }
        return i;
    }

    private static Block block(String id) {
        return Block.byItem(item(id));
    }

    private static EntityType<?> entity(String id) {
        return EntityType.byString(id).orElseThrow(() -> new IllegalStateException("entité absente : " + id));
    }

    /** Rangée de terre à cheval sur la frontière. */
    private static void row(BenchSite s) {
        for (int x = -5; x <= 1; x++) {
            s.set(x, 0, 0, Blocks.DIRT);
        }
    }

    /** L'acteur se tient dehors et regarde comme demandé. */
    private static void look(BenchSite s, double x, double y, float yaw, float pitch) {
        BlockPos o = s.at(0, 0, 0);
        s.actor.absMoveTo(o.getX() + x + .5, o.getY() + y, o.getZ() + .5, yaw, pitch);
        s.actor.setYHeadRot(yaw);
        s.actor.yHeadRotO = yaw;
        s.actor.setOldPosAndRot();
    }

    // --- TaCZ

    private static void tacz(List<BenchCase> l) {
        l.add(BenchCase.later("TaCZ : balle sur une vache", 30, s -> {
            Cow cow = s.spawn(EntityType.COW, -3, 0, 0);
            cow.setNoAi(true);
            s.memo.put("vache", cow);
        }, s -> {
            look(s, 4, 0, 90, 8);
            TaczGuns.shoot(s.actor, "glock_17", 8, 90);
        }, s -> {
            Cow cow = (Cow) s.memo.get("vache");
            return !cow.isAlive() || cow.getHealth() < cow.getMaxHealth();
        }));
        l.add(BenchCase.later("TaCZ : balle dans une vitre", 30, s -> {
            s.set(-3, 0, 0, Blocks.GLASS);
            s.set(-3, 1, 0, Blocks.GLASS);
        }, s -> {
            look(s, 4, 0, 90, 8);
            TaczGuns.shoot(s.actor, "glock_17", 8, 90);
        }, s -> !s.is(-3, 0, 0, Blocks.GLASS) || !s.is(-3, 1, 0, Blocks.GLASS)));
        l.add(BenchCase.later("TaCZ : roquette", 60, s -> {
            for (int z = -1; z <= 1; z++) {
                for (int y = 0; y <= 2; y++) {
                    s.set(-5, y, z, Blocks.DIRT);
                }
            }
        }, s -> {
            look(s, 6, 0, 90, 2);
            TaczGuns.shoot(s.actor, "rpg7", 2, 90);
        }, s -> !s.is(-5, 0, 0, Blocks.DIRT) || !s.is(-5, 1, 0, Blocks.DIRT) || !s.is(-5, 2, 0, Blocks.DIRT)));
    }

    // --- outils de construction

    private static void constructionWand(List<BenchCase> l) {
        l.add(BenchCase.now("Construction Wand : rangée prolongée", BenchPack::row, s -> {
            // pas dans la case à remplir
            look(s, 3, 0, 90, 60);
            s.hold(new ItemStack(item("constructionwand:infinity_wand")));
            s.actor.getInventory().setItem(5, new ItemStack(Items.DIRT, 64));
            s.click(1, 0, 0, Direction.UP);
        }, s -> s.is(-3, 1, 0, Blocks.DIRT)));
    }

    private static final String GADGET = "com.direwolf20.buildinggadgets2.util.GadgetNBT";
    private static final String MODES = "com.direwolf20.buildinggadgets2.util.modes.";

    /** Gadget chargé et réglé sur la terre, en main. */
    private static ItemStack gadget(BenchSite s, String id) {
        ItemStack g = new ItemStack(item("buildinggadgets2:" + id));
        g.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> {
            for (int i = 0; i < 500; i++) {
                e.receiveEnergy(100_000, false);
            }
        });
        s.actor.getInventory().setItem(5, new ItemStack(Items.DIRT, 64));
        s.actor.getInventory().setItem(6, new ItemStack(Items.DIRT, 64));
        s.hold(g);
        return g;
    }

    private static void use(BenchSite s) {
        s.actor.gameMode.useItem(s.actor, s.level, s.actor.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static void gadgets(List<BenchCase> l) {
        l.add(BenchCase.later("Building Gadgets : construire", 120, s -> {}, s -> {
            ItemStack g = gadget(s, "gadget_building");
            Class<?> nbt = Reflect.type(GADGET);
            Reflect.call(nbt, "setGadgetBlockState", g, Blocks.DIRT.defaultBlockState());
            Reflect.call(nbt, "setToolRange", g, 8);
            Reflect.call(nbt, "toggleSetting", g, "placeontop");
            Reflect.call(nbt, "setMode", g, Reflect.make(MODES + "HorizontalRow", false));
            look(s, 1, 0, 90, 90);
            use(s);
        }, s -> s.is(-3, 0, 0, Blocks.DIRT)));
        l.add(BenchCase.later("Building Gadgets : échanger", 120, s -> {}, s -> {
            ItemStack g = gadget(s, "gadget_exchanging");
            Class<?> nbt = Reflect.type(GADGET);
            Reflect.call(nbt, "setGadgetBlockState", g, Blocks.DIRT.defaultBlockState());
            Reflect.call(nbt, "setToolRange", g, 11);
            Reflect.call(nbt, "setMode", g, Reflect.make(MODES + "Surface", true));
            look(s, 1, 0, 90, 90);
            use(s);
        }, s -> s.is(-3, -1, 0, Blocks.DIRT)));
        l.add(BenchCase.later("Building Gadgets : détruire", 60, s -> {
            for (int x = -5; x <= 1; x++) {
                s.set(x, 1, 0, Blocks.DIRT);
            }
        }, s -> {
            ItemStack g = gadget(s, "gadget_destruction");
            Reflect.call(Reflect.type(GADGET), "setToolValue", g, 8, "depth");
            look(s, 4, 0, 90, 0);
            use(s);
        }, s -> !s.is(-3, 1, 0, Blocks.DIRT)));
        // ce qu'on a détruit avant que le terrain soit pris ne se remet pas après
        l.add(BenchCase.later("Building Gadgets : annuler une destruction", 120, s -> {}, s -> {
            ItemStack g = gadget(s, "gadget_destruction");
            String types = "com.direwolf20.buildinggadgets2.";
            Object undo = Reflect.get(Reflect.type(types + "common.events.ServerBuildList$BuildType"), "UNDO_DESTROY");
            Object dirt = Reflect.make(types + "util.datatypes.StatePos", Blocks.DIRT.defaultBlockState(), s.at(-3, 0, 0));
            Reflect.call(Reflect.type(types + "common.events.ServerTickHandler"), "addToMap", java.util.UUID.randomUUID(), dirt, s.level, (byte) 0, s.actor, false, false, g, undo, false, BlockPos.ZERO);
        }, s -> s.is(-3, 0, 0, Blocks.DIRT)));
    }

    private static void ultimine(List<BenchCase> l) {
        l.add(BenchCase.now("FTB Ultimine : rangée cassée d'un coup", BenchPack::row, s -> {
            look(s, 1, 1, 90, 90);
            s.hold(new ItemStack(Items.DIAMOND_SHOVEL));
            s.actor.getFoodData().setFoodLevel(20);
            Object mod = Reflect.get(Reflect.type("dev.ftb.mods.ftbultimine.FTBUltimine"), "instance");
            Reflect.call(mod, "setKeyPressed", s.actor, true);
            try {
                s.actor.gameMode.destroyBlock(s.at(1, 0, 0));
            } finally {
                Reflect.call(mod, "setKeyPressed", s.actor, false);
            }
        }, ROW_BROKEN));
    }

    private static void apotheosis(List<BenchCase> l) {
        l.add(BenchCase.now("Apotheosis : casse en rayon", s -> {
            for (int x = -5; x <= 1; x++) {
                s.set(x, 0, 0, Blocks.DIRT);
            }
        }, s -> {
            look(s, 1, 1, 90, 90);
            s.hold(new ItemStack(Items.DIAMOND_SHOVEL));
            Reflect.call(Reflect.type("dev.shadowsoffire.apotheosis.adventure.affix.effect.RadialAffix"), "breakBlockRadius", s.actor, s.at(1, 0, 0), 9, 9, 0, 0, .5F);
        }, ROW_BROKEN));
    }

    // --- machines

    private static void miner(List<BenchCase> l) {
        l.add(BenchCase.later("Mekanism : mineur numérique", 300, s -> s.set(-3, 0, 0, Blocks.DIRT), s -> {
            int x = s.stranger ? 6 : -9;
            look(s, x + 3, 0, 90, 0);
            s.hold(new ItemStack(item("mekanism:digital_miner")));
            s.click(x, -1, 0, Direction.UP);
            Object tile = s.level.getBlockEntity(s.at(x, 0, 0));
            if (tile == null) {
                throw new IllegalStateException("mineur non posé");
            }
            Reflect.call(Reflect.call(tile, "getEnergyContainer"), "setEnergy", Reflect.call(Reflect.type("mekanism.api.math.FloatingLong"), "createConst", 1_000_000_000L));
            int y = s.at(0, 0, 0).getY();
            Reflect.call(tile, "setRadius", 10);
            Reflect.call(tile, "setMaxY", y);
            Reflect.call(tile, "setMinY", y);
            // sans filtre et inversé : il prend tout ce qui est à cette hauteur
            Reflect.call(tile, "toggleInverse");
            Reflect.call(tile, "start");
        }, ROW_BROKEN));
    }

    private static void shell(List<BenchCase> l) {
        l.add(BenchCase.now("Create Big Cannons : obus explosif", s -> s.set(-3, 0, 0, Blocks.GLASS), s -> {
            Entity shell = s.spawn(entity("createbigcannons:he_shell"), -3, 1.5, 0);
            ((Projectile) shell).setOwner(s.actor);
            Reflect.call(shell, "detonate", Vec3.atCenterOf(s.at(-3, 1, 0)));
            shell.discard();
        }, s -> !s.is(-3, 0, 0, Blocks.GLASS)));
    }

    private static void mine(List<BenchCase> l) {
        // une mine n'a pas d'auteur : refusée dans tout Domaine, même au propriétaire ; son témoin explose au-dehors
        l.add(BenchCase.now("SecurityCraft : mine (témoin hors du Domaine)", s -> s.set(s.stranger ? -1 : 6, 0, 0, Blocks.GLASS), s -> {
            int x = s.stranger ? 1 : 4;
            Block mine = block("securitycraft:mine");
            s.set(x, 0, 0, mine);
            Reflect.call(mine, "explode", s.level, s.at(x, 0, 0));
        }, s -> !s.is(s.stranger ? -1 : 6, 0, 0, Blocks.GLASS)));
    }

    /** Ce liquide n'en est pas un pour le jeu : il a ses propres règles d'écoulement. */
    private static void lumisene(List<BenchCase> l) {
        l.add(BenchCase.later("Supplementaries : lumisène qui coule", 60, s -> {}, s -> {
            Block liquid = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("supplementaries:lumisene"));
            for (int z = -2; z <= 2; z++) {
                s.set(s.from(-1), 0, z, liquid);
            }
        }, s -> java.util.stream.IntStream.rangeClosed(-4, 4).anyMatch(z -> !s.get(s.stranger ? 0 : -2, 0, z).isAir())));
    }

    /** Les créatures n'ont pas de maître : le témoin agit hors du Domaine. */
    private static void chaos(List<BenchCase> l) {
        l.add(chaos("toiles de la Mère araignée", "MotherSpiderDeathTimeIsReachedProcedure", true));
        l.add(chaos("neige du Krampus qui apparaît", "KrampusPriNachalnomPrizyvieSushchnostiProcedure", false));
    }

    private static BenchCase chaos(String what, String procedure, boolean onItsTurn) {
        return BenchCase.now("Born in Chaos : " + what + " (témoin hors du Domaine)", s -> {}, s -> {
            int x = s.stranger ? 1 : 5;
            Cow mob = s.spawn(EntityType.COW, x, 0, 0);
            BlockPos p = s.at(x, 0, 0);
            MachineScope.entity(onItsTurn ? mob : null);
            try {
                Reflect.call(Reflect.type("net.mcreator.borninchaosv.procedures." + procedure), "execute", s.level, p.getX() + .5, (double) p.getY(), p.getZ() + .5, mob);
            } finally {
                MachineScope.entity(null);
                mob.discard();
            }
        }, s -> !s.get(s.stranger ? 0 : 4, 0, 0).isAir());
    }

    /** Un robot tourné vers l'intérieur, avec son module. */
    private static Object robotModule(BenchSite s) {
        Entity robot = s.spawn(entity("oc2r:robot"), s.from(-2), 0, 0);
        robot.setYRot(90);
        Capability<?> api = (Capability<?>) Reflect.call(Reflect.type("li.cil.oc2.common.capabilities.Capabilities"), "robot");
        Object brain = robot.getCapability(api).resolve().orElseThrow(() -> new IllegalStateException("robot sans interface"));
        ((ItemStackHandler) Reflect.call(robot, "getInventory")).setStackInSlot(0, new ItemStack(Items.DIRT, 8));
        return Reflect.make("li.cil.oc2.common.bus.device.rpc.item.BlockOperationsModuleDevice", new ItemStack(item("oc2r:block_operations_module")), robot, brain);
    }

    private static void robot(List<BenchCase> l) {
        l.add(BenchCase.now("OC2R : robot qui casse", s -> {
            s.set(0, 0, 0, Blocks.DIRT);
            s.set(-3, 0, 0, Blocks.DIRT);
        }, s -> Reflect.call(robotModule(s), "excavate"), s -> !s.is(s.stranger ? 0 : -3, 0, 0, Blocks.DIRT)));
        l.add(BenchCase.now("OC2R : robot qui pose", s -> {}, s -> Reflect.call(robotModule(s), "place"), s -> s.is(s.stranger ? 0 : -3, 0, 0, Blocks.DIRT)));
    }

    /** Le véhicule est joué par sa porte de sortie : tout ce qu'il casse passe par là, au nom de son conducteur. */
    private static void vehicle(List<BenchCase> l) {
        l.add(BenchCase.now("Immersive Vehicles : bloc écrasé", s -> s.set(-3, 0, 0, Blocks.DIRT), s -> {
            Object world = Reflect.call(Reflect.type("mcinterface1201.WrapperWorld"), "getWrapperFor", s.level);
            BlockPos p = s.at(-3, 0, 0);
            Object at = Reflect.make("minecrafttransportsimulator.baseclasses.Point3D", (double) p.getX(), (double) p.getY(), (double) p.getZ());
            Object before = MachineScope.announce(s.actor);
            try {
                Reflect.call(world, "destroyBlock", at, true);
            } finally {
                MachineScope.announce(before);
            }
        }, ROW_BROKEN));
    }
}
