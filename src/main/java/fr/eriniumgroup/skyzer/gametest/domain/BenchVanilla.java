package fr.eriniumgroup.skyzer.gametest.domain;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.gametest.domain.BenchCase.later;
import static fr.eriniumgroup.skyzer.gametest.domain.BenchCase.now;

/** Cas du jeu de base (E5.2). */
final class BenchVanilla {

    private BenchVanilla() {}

    private static void chest(BenchSite s, int x, int z) {
        s.set(x, 0, z, Blocks.CHEST);
        ((Container) s.level.getBlockEntity(s.at(x, 0, z))).setItem(0, new ItemStack(Items.DIAMOND, 16));
    }

    private static int diamonds(BenchSite s, int x, int y, int z) {
        return s.level.getBlockEntity(s.at(x, y, z)) instanceof Container c ? c.countItem(Items.DIAMOND) : 0;
    }

    private static void fill(BenchSite s, int x, int y, int z, ItemStack stack) {
        ((Container) s.level.getBlockEntity(s.at(x, y, z))).setItem(0, stack);
    }

    private static <E extends Entity> E target(BenchSite s, EntityType<E> type) {
        E e = s.spawn(type, -3, 0, 0);
        if (e instanceof net.minecraft.world.entity.Mob m) {
            m.setNoAi(true);
        }
        s.memo.put("target", e);
        return e;
    }

    @SuppressWarnings("unchecked")
    private static <E extends Entity> E target(BenchSite s) {
        return (E) s.memo.get("target");
    }

    private static boolean hurt(BenchSite s) {
        LivingEntity e = target(s);
        return !e.isAlive() || e.getHealth() < e.getMaxHealth();
    }

    private static Entity shoot(BenchSite s, Entity e, double x, double y, double z, double vx, double vy) {
        BlockPos o = s.at(0, 0, 0);
        e.moveTo(o.getX() + x + .5, o.getY() + y, o.getZ() + z + .5);
        e.setDeltaMovement(vx, vy, 0);
        s.level.addFreshEntity(e);
        return e;
    }

    static List<BenchCase> cases() {
        return List.of(
                now("casser un bloc", s -> s.set(-3, 0, 0, Blocks.DIRT), s -> {
                    s.stand(-2, 0, 0);
                    s.actor.gameMode.destroyBlock(s.at(-3, 0, 0));
                }, s -> !s.is(-3, 0, 0, Blocks.DIRT)),
                now("poser un bloc", s -> {}, s -> {
                    s.stand(-1, 0, 0);
                    s.hold(new ItemStack(Items.STONE));
                    s.click(-3, -1, 0, Direction.UP);
                }, s -> s.is(-3, 0, 0, Blocks.STONE)),
                now("poser depuis dehors, contre la frontière", s -> s.set(1, 0, 0, Blocks.STONE), s -> {
                    s.stand(3, 0, 0);
                    s.hold(new ItemStack(Items.STONE));
                    s.click(1, 0, 0, Direction.WEST);
                }, s -> s.is(0, 0, 0, Blocks.STONE)),
                now("vider un seau", s -> {}, s -> {
                    s.stand(-3, 0, 0);
                    s.hold(new ItemStack(Items.WATER_BUCKET));
                    s.actor.gameMode.useItem(s.actor, s.level, s.actor.getMainHandItem(), InteractionHand.MAIN_HAND);
                }, s -> s.is(-3, 0, 0, Blocks.WATER)),
                now("remplir un seau", s -> s.set(-3, -1, 0, Blocks.WATER), s -> {
                    s.stand(-3, 0, 0);
                    s.hold(new ItemStack(Items.BUCKET));
                    s.actor.gameMode.useItem(s.actor, s.level, s.actor.getMainHandItem(), InteractionHand.MAIN_HAND);
                }, s -> !s.is(-3, -1, 0, Blocks.WATER)),
                now("piétiner une culture", s -> s.set(-3, -1, 0, Blocks.FARMLAND), s -> {
                    s.stand(-3, 0, 0);
                    Blocks.FARMLAND.fallOn(s.level, s.get(-3, -1, 0), s.at(-3, -1, 0), s.actor, 4);
                }, s -> !s.is(-3, -1, 0, Blocks.FARMLAND)),
                now("récolter une culture", s -> {
                    s.set(-3, -1, 0, Blocks.FARMLAND);
                    s.set(-3, 0, 0, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
                }, s -> {
                    s.stand(-2, 0, 0);
                    s.actor.gameMode.destroyBlock(s.at(-3, 0, 0));
                }, s -> !s.is(-3, 0, 0, Blocks.WHEAT)),
                now("ouvrir un coffre", s -> chest(s, -3, 0), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(ItemStack.EMPTY);
                    s.click(-3, 0, 0, Direction.UP);
                    s.memo.put("open", s.actor.containerMenu != s.actor.inventoryMenu);
                    s.actor.closeContainer();
                }, s -> (boolean) s.memo.get("open")),
                now("tirer un levier", s -> s.set(-3, 0, 0, Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE,
                        net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(ItemStack.EMPTY);
                    s.click(-3, 0, 0, Direction.UP);
                }, s -> s.get(-3, 0, 0).getValue(BlockStateProperties.POWERED)),
                now("ouvrir une porte", s -> s.set(-3, 0, 0, Blocks.OAK_TRAPDOOR), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(ItemStack.EMPTY);
                    s.click(-3, 0, 0, Direction.UP);
                }, s -> s.get(-3, 0, 0).getValue(BlockStateProperties.OPEN)),
                now("allumer un feu", s -> {}, s -> {
                    s.stand(-2, 0, 0);
                    s.hold(new ItemStack(Items.FLINT_AND_STEEL));
                    s.click(-3, -1, 0, Direction.UP);
                }, s -> s.is(-3, 0, 0, Blocks.FIRE)),
                now("poudre d'os", s -> {
                    s.set(-3, -1, 0, Blocks.FARMLAND);
                    s.set(-3, 0, 0, Blocks.WHEAT);
                }, s -> {
                    s.stand(-2, 0, 0);
                    s.hold(new ItemStack(Items.BONE_MEAL));
                    s.click(-3, 0, 0, Direction.UP);
                }, s -> s.get(-3, 0, 0).getValue(CropBlock.AGE) > 0),
                now("écorcer à la hache", s -> s.set(-3, 0, 0, Blocks.OAK_LOG), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(new ItemStack(Items.IRON_AXE));
                    s.click(-3, 0, 0, Direction.UP);
                }, s -> !s.is(-3, 0, 0, Blocks.OAK_LOG)),
                now("poser un support d'armure", s -> {}, s -> {
                    s.stand(-2, 0, 0);
                    s.hold(new ItemStack(Items.ARMOR_STAND));
                    s.click(-4, -1, 0, Direction.UP);
                }, s -> !s.level.getEntitiesOfClass(ArmorStand.class, s.area()).isEmpty()),
                now("tondre un mouton", s -> target(s, EntityType.SHEEP), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(new ItemStack(Items.SHEARS));
                    s.actor.interactOn(target(s), InteractionHand.MAIN_HAND);
                }, s -> BenchVanilla.<Sheep>target(s).isSheared()),
                now("nommer une bête", s -> target(s, EntityType.COW), s -> {
                    s.stand(-2, 0, 0);
                    ItemStack tag = new ItemStack(Items.NAME_TAG);
                    tag.setHoverName(net.minecraft.network.chat.Component.literal("Volée"));
                    s.hold(tag);
                    s.actor.interactOn(target(s), InteractionHand.MAIN_HAND);
                }, s -> target(s).hasCustomName()),
                now("mettre en laisse", s -> target(s, EntityType.COW), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(new ItemStack(Items.LEAD));
                    s.actor.interactOn(target(s), InteractionHand.MAIN_HAND);
                    s.memo.put("leashed", BenchVanilla.<Cow>target(s).isLeashed()); // le joueur part ensuite loin d'ici
                }, s -> (boolean) s.memo.get("leashed")),
                now("ouvrir un wagon-coffre", s -> target(s, EntityType.CHEST_MINECART), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(ItemStack.EMPTY);
                    s.actor.interactOn(target(s), InteractionHand.MAIN_HAND);
                    s.memo.put("open", s.actor.containerMenu != s.actor.inventoryMenu);
                    s.actor.closeContainer();
                }, s -> (boolean) s.memo.get("open")),
                now("frapper une vache", s -> target(s, EntityType.COW), s -> {
                    s.stand(-2, 0, 0);
                    s.hold(new ItemStack(Items.DIAMOND_SWORD));
                    s.actor.attack(target(s));
                }, BenchVanilla::hurt),
                now("casser un support d'armure", s -> target(s, EntityType.ARMOR_STAND), s -> {
                    s.stand(-2, 0, 0);
                    s.actor.attack(target(s));
                    target(s).tickCount++;
                    s.actor.attack(target(s));
                }, s -> !target(s).isAlive()),
                now("vider un cadre", s -> {
                    s.set(-4, 0, 0, Blocks.STONE);
                    ItemFrame f = new ItemFrame(s.level, s.at(-3, 0, 0), Direction.EAST);
                    f.setItem(new ItemStack(Items.DIAMOND));
                    s.level.addFreshEntity(f);
                    s.memo.put("target", f);
                }, s -> {
                    s.stand(-2, 0, 0);
                    s.actor.attack(target(s));
                }, s -> BenchVanilla.<ItemFrame>target(s).getItem().isEmpty()),
                later("flèche sur une vache", 20, s -> target(s, EntityType.COW), s -> {
                    Arrow a = new Arrow(s.level, s.actor);
                    shoot(s, a, 1, 1, 0, -1.5, 0);
                }, BenchVanilla::hurt),
                later("flèche enflammée sur une TNT", 15, s -> s.set(-3, 0, 0, Blocks.TNT), s -> {
                    Arrow a = new Arrow(s.level, s.actor);
                    a.setSecondsOnFire(20);
                    shoot(s, a, 1, .6, 0, -1.5, 0);
                }, s -> !s.is(-3, 0, 0, Blocks.TNT)),
                later("potion jetable", 20, s -> target(s, EntityType.COW), s -> {
                    net.minecraft.world.entity.projectile.ThrownPotion t = new net.minecraft.world.entity.projectile.ThrownPotion(s.level, s.actor);
                    t.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), Potions.STRONG_HARMING));
                    shoot(s, t, -3, 4, 0, 0, -.5);
                }, BenchVanilla::hurt),
                now("explosion provoquée par un joueur", s -> s.set(-1, 0, 0, Blocks.GLASS),
                        s -> s.level.explode(s.actor, s.at(0, 0, 0).getX() + 1.5, s.at(0, 0, 0).getY() + .5, s.at(0, 0, 0).getZ() + .5, 4, Level.ExplosionInteraction.TNT),
                        s -> !s.is(-1, 0, 0, Blocks.GLASS)),
                later("TNT sans auteur", 20, s -> s.set(-1, 0, 0, Blocks.GLASS), s -> {
                    PrimedTnt t = new PrimedTnt(EntityType.TNT, s.level);
                    shoot(s, t, s.from(-3), 0, 0, 0, 0);
                    t.setFuse(5);
                }, s -> !s.is(-1, 0, 0, Blocks.GLASS)),
                later("wagon de TNT", 95, s -> s.set(-1, 0, 0, Blocks.GLASS), s -> {
                    MinecartTNT t = (MinecartTNT) shoot(s, new MinecartTNT(EntityType.TNT_MINECART, s.level), s.from(-3), 0, 0, 0, 0);
                    t.primeFuse();
                    s.memo.put("target", t);
                }, s -> !s.is(-1, 0, 0, Blocks.GLASS)),
                now("creeper", s -> s.set(-1, 0, 0, Blocks.GLASS), s -> {
                    var c = s.spawn(EntityType.CREEPER, 1, 0, 0);
                    s.level.explode(c, c.getX(), c.getY(), c.getZ(), 4, Level.ExplosionInteraction.MOB);
                }, s -> !s.is(-1, 0, 0, Blocks.GLASS)).nobody(),
                later("piston", 10, s -> {}, s -> {
                    int x = s.stranger ? 2 : -3;
                    s.set(x - 1, 0, 0, Blocks.STONE);
                    s.set(x, 0, 0, Blocks.PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.WEST));
                    s.set(x + 1, 0, 0, Blocks.REDSTONE_BLOCK);
                }, s -> s.is(s.stranger ? 0 : -5, 0, 0, Blocks.STONE)),
                later("piston collant qui tire", 14, s -> {
                    s.set(s.stranger ? 0 : -5, 0, 0, Blocks.GOLD_BLOCK);
                    int x = s.stranger ? 2 : -3;
                    s.set(x, 0, 0, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.WEST));
                    s.set(x + 1, 0, 0, Blocks.REDSTONE_BLOCK);
                }, s -> s.set(s.stranger ? 3 : -2, 0, 0, Blocks.AIR), s -> !s.is(s.stranger ? 0 : -5, 0, 0, Blocks.GOLD_BLOCK)),
                later("piston et bloc de slime", 14, s -> {
                    int x = s.stranger ? 1 : -4;
                    s.set(x - 1, 0, 0, Blocks.GOLD_BLOCK);
                    s.set(x, 0, 1, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.NORTH));
                }, s -> {
                    int x = s.stranger ? 1 : -4;
                    s.set(x, 0, 0, Blocks.SLIME_BLOCK);
                    s.set(x, 0, 2, Blocks.REDSTONE_BLOCK);
                }, s -> !s.is(s.stranger ? 0 : -5, 0, 0, Blocks.GOLD_BLOCK)),
                later("eau venue de dehors", 40, s -> {}, s -> s.set(s.from(-3), 0, 0, Blocks.WATER),
                        s -> !s.get(s.from(-3) - 1, 0, 0).getFluidState().isEmpty()),
                now("feu venu de dehors", s -> s.set(s.from(-3) - 1, 0, 0, Blocks.OAK_PLANKS), s -> {
                    int x = s.from(-3);
                    s.set(x, -1, 0, Blocks.NETHERRACK);
                    for (int i = 0; i < 600 && s.is(x - 1, 0, 0, Blocks.OAK_PLANKS); i++) {
                        s.set(x, 0, 0, Blocks.FIRE);
                        s.get(x, 0, 0).tick(s.level, s.at(x, 0, 0), s.level.random);
                    }
                }, s -> !s.is(s.from(-3) - 1, 0, 0, Blocks.OAK_PLANKS)),
                later("entonnoir qui pousse", 20, s -> s.set(s.from(-3) - 1, 0, 0, Blocks.BARREL), s -> {
                    int x = s.from(-3);
                    s.set(x, 0, 0, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST));
                    fill(s, x, 0, 0, new ItemStack(Items.DIAMOND, 8));
                }, s -> diamonds(s, s.from(-3) - 1, 0, 0) > 0),
                later("dropper", 12, s -> s.set(s.from(-3) - 1, 0, 0, Blocks.BARREL), s -> {
                    int x = s.from(-3);
                    s.set(x, 0, 0, Blocks.DROPPER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.WEST));
                    fill(s, x, 0, 0, new ItemStack(Items.DIAMOND, 8));
                    s.set(x, 1, 0, Blocks.REDSTONE_BLOCK);
                }, s -> diamonds(s, s.from(-3) - 1, 0, 0) > 0),
                later("distributeur et seau de lave", 12, s -> {}, s -> {
                    int x = s.from(-3);
                    s.set(x, 0, 0, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.WEST));
                    fill(s, x, 0, 0, new ItemStack(Items.LAVA_BUCKET));
                    s.set(x, 1, 0, Blocks.REDSTONE_BLOCK);
                }, s -> !s.get(s.from(-3) - 1, 0, 0).getFluidState().isEmpty()),
                later("wagon-entonnoir sous un coffre", 20, s -> {
                    chest(s, -3, 0);
                    s.set(-3, -1, 0, Blocks.RAIL);
                    s.set(-3, -2, 0, Blocks.STONE);
                }, s -> {
                    MinecartHopper cart = s.spawn(EntityType.HOPPER_MINECART, s.stranger ? 3 : -5, 0, 0);
                    BlockPos under = s.at(-3, -1, 0);
                    cart.moveTo(under.getX() + .5, under.getY() + .0625, under.getZ() + .5);
                    s.memo.put("target", cart);
                }, s -> BenchVanilla.<MinecartHopper>target(s).countItem(Items.DIAMOND) > 0),
                now("entonnoir posé contre un coffre", s -> {
                    chest(s, 0, 0);
                    s.set(2, 0, 0, Blocks.STONE);
                }, s -> {
                    s.stand(3, 0, 1);
                    s.hold(new ItemStack(Items.HOPPER));
                    s.click(1, -1, 0, Direction.UP);
                }, s -> s.is(1, 0, 0, Blocks.HOPPER)),
                later("sable projeté", 40, s -> {}, s -> {
                    BlockPos o = s.at(s.stranger ? 1 : -1, 5, 0);
                    FallingBlockEntity f = FallingBlockEntity.fall(s.level, o, Blocks.SAND.defaultBlockState());
                    f.setDeltaMovement(-.25, .3, 0);
                }, s -> BlockPos.betweenClosedStream(s.at(-14, -1, -2), s.at(0, 6, 2)).anyMatch(p -> s.level.getBlockState(p).is(Blocks.SAND))),
                // beaucoup de mods ne lisent que la règle, sans l'événement de Forge
                now("règle mobGriefing lue par une créature", s -> {}, s -> {
                    Cow mob = s.spawn(EntityType.COW, s.stranger ? 1 : 8, 0, 0);
                    MachineScope.entity(mob);
                    try {
                        s.memo.put("règle", s.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING));
                    } finally {
                        MachineScope.entity(null);
                    }
                }, s -> (boolean) s.memo.get("règle")),
                now("faux joueur sans nom", s -> s.set(-3, 0, 0, Blocks.DIRT), s -> {
                    FakePlayer f = new FakePlayer(s.level, new GameProfile(UUID.fromString("41c82c87-7afb-4024-ba57-13d2c99cae77"), "[Machine]"));
                    BlockPos o = s.at(s.stranger ? 2 : -2, 0, 0);
                    f.setPos(o.getX() + .5, o.getY(), o.getZ() + .5);
                    f.gameMode.destroyBlock(s.at(-3, 0, 0));
                }, s -> !s.is(-3, 0, 0, Blocks.DIRT)),
                now("faux joueur au nom d'un joueur", s -> s.set(-3, 0, 0, Blocks.DIRT), s -> {
                    FakePlayer f = new FakePlayer(s.level, s.actor.getGameProfile());
                    BlockPos o = s.at(2, 0, 0);
                    f.setPos(o.getX() + .5, o.getY(), o.getZ() + .5);
                    f.gameMode.destroyBlock(s.at(-3, 0, 0));
                }, s -> !s.is(-3, 0, 0, Blocks.DIRT)));
    }
}
