package fr.eriniumgroup.skyzer.protection.guard;

import com.simibubi.create.content.contraptions.Contraption;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Ce que les ponts vers les mods ont en commun. Les mods optionnels ne sont jamais nommés à la compilation : leurs champs
 * se lisent par réflexion, et seulement quand un Domaine est en jeu. Une lecture qui échoue vaut un refus.
 */
public final class ModBridge {

    private static final Map<String, Optional<Field>> FIELDS = new ConcurrentHashMap<>();
    private static final Map<String, Optional<Method>> METHODS = new ConcurrentHashMap<>();
    private static final Map<String, Object> CONSTANTS = new ConcurrentHashMap<>();

    private ModBridge() {}

    // ---------------------------------------------------------------- lecture

    @Nullable
    public static Object field(Object target, String name) {
        Optional<Field> field = FIELDS.computeIfAbsent(target.getClass().getName() + "#" + name, k -> {
            for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return Optional.of(f);
                } catch (NoSuchFieldException ignored) {
                    // plus haut dans la hiérarchie
                }
            }
            SkyzerBeyond.LOGGER.warn("[Domains] missing field: {}", k);
            return Optional.empty();
        });
        try {
            return field.isPresent() ? field.get().get(target) : null;
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    /** Appelle la méthode publique de ce nom qui accepte ces arguments. */
    @Nullable
    public static Object call(Object target, String name, Object... args) {
        Optional<Method> method = METHODS.computeIfAbsent(target.getClass().getName() + "#" + name + "/" + Arrays.toString(Arrays.stream(args).map(Object::getClass).toArray()), k -> {
            for (Method m : target.getClass().getMethods()) {
                if (m.getName().equals(name) && accepts(m.getParameterTypes(), args)) {
                    m.setAccessible(true);
                    return Optional.of(m);
                }
            }
            SkyzerBeyond.LOGGER.warn("[Domains] missing method: {}", k);
            return Optional.empty();
        });
        try {
            return method.isPresent() ? method.get().invoke(target, args) : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static boolean accepts(Class<?>[] types, Object[] args) {
        if (types.length != args.length) {
            return false;
        }
        for (int i = 0; i < args.length; i++) {
            if (!types[i].isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    /** Valeur d'une énumération qui n'est pas visible d'ici. */
    public static Object constant(String type, String name) {
        return CONSTANTS.computeIfAbsent(type + "#" + name, k -> {
            try {
                return Arrays.stream(Class.forName(type).getEnumConstants()).filter(c -> ((Enum<?>) c).name().equals(name)).findFirst().orElseThrow();
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(k, e);
            }
        });
    }

    // ---------------------------------------------------------------- machines

    /** Un engin de Create agit au nom du lieu où il a été assemblé. */
    public static boolean contraption(@Nullable Contraption engine, Level level, BlockPos to, DomainAction action) {
        var origin = (Object) engine instanceof EngineOrigin o ? o.skyzer$origin() : null;
        boolean here = origin != null && engine.anchor != null && origin.getString("dim").equals(level.dimension().location().toString());
        return TerrainGuard.engine(level, here ? engine.anchor : null, to, Actor.engine(engine, "create"), action);
    }

    /** Un engin démonté chez le voisin : le bloc tombe en objet, avec le contenu de son coffre. */
    public static void dropContraptionBlock(Contraption engine, ServerLevel level, BlockPos at, BlockState state, StructureBlockInfo info) {
        Block.dropResources(state, level, at);
        var stock = engine.getStorage().getAllItemStorages().get(info.pos());
        if (stock != null) {
            for (int i = 0; i < stock.getSlots(); i++) {
                Block.popResource(level, at, stock.getStackInSlot(i).copy());
                stock.setStackInSlot(i, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
    }

    /** Ce joueur peut-il construire dans tous les chunks de ce pavé ? */
    public static boolean box(ServerPlayer p, BlockPos a, BlockPos b) {
        if (DomainIndex.isEmpty()) {
            return true;
        }
        int x1 = Math.max(a.getX(), b.getX()), z1 = Math.max(a.getZ(), b.getZ());
        for (int x = Math.min(a.getX(), b.getX()) >> 4; x <= x1 >> 4; x++) {
            for (int z = Math.min(a.getZ(), b.getZ()) >> 4; z <= z1 >> 4; z++) {
                if (!TerrainGuard.check(p.level(), new BlockPos(x << 4, a.getY(), z << 4), p, DomainAction.BUILD)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Salve de mana : son lanceur s'il est connu, sinon le bloc qui l'a tirée. */
    public static boolean burst(Projectile burst, BlockPos from, BlockPos hit) {
        Level level = burst.level();
        if (TerrainGuard.free(level, hit)) {
            return true;
        }
        return burst.getOwner() == null && level.isInWorldBounds(from)
                ? TerrainGuard.machine(level, from, hit, DomainAction.BUILD, "botania")
                : TerrainGuard.allows(level, hit, Actor.of(burst), DomainAction.BUILD);
    }

    /** Vrai si ce projectile touche un bloc interdit à son auteur ; il disparaît alors. */
    public static boolean stopped(Projectile shot, HitResult hit) {
        if (!(hit instanceof BlockHitResult b) || TerrainGuard.free(shot.level(), b.getBlockPos())
                || TerrainGuard.allows(shot.level(), b.getBlockPos(), Actor.of(shot), DomainAction.BUILD)) {
            return false;
        }
        shot.discard();
        return true;
    }

    /** Une machine vise un lieu, peut-être dans un autre monde. */
    private static boolean remote(BlockEntity machine, @Nullable ServerLevel level, BlockPos to, String source) {
        Level home = machine.getLevel();
        if (home == null || level == null || home.isClientSide) {
            return true;
        }
        return level == home ? TerrainGuard.machine(home, machine.getBlockPos(), to, DomainAction.CONTAINER, source)
                : TerrainGuard.allows(level, to, Actor.machine(home, machine.getBlockPos(), source), DomainAction.CONTAINER);
    }

    /** Toutes les cibles d'un module de Modular Routers. */
    public static boolean routerTargets(Object module, BlockEntity router) {
        if (DomainIndex.isEmpty() || router.getLevel() == null || router.getLevel().isClientSide || !(field(module, "targets") instanceof List<?> targets)) {
            return true;
        }
        for (Object target : targets) {
            if (target != null && field(target, "gPos") instanceof GlobalPos at
                    && !remote(router, router.getLevel().getServer().getLevel(at.dimension()), at.pos(), "modularrouters")) {
                return false;
            }
        }
        return true;
    }

    public static boolean cyclicTarget(BlockEntity machine, @Nullable Object target) {
        if (target == null || DomainIndex.isEmpty() || machine.getLevel() == null) {
            return true;
        }
        return call(target, "getPos") instanceof BlockPos to
                && remote(machine, call(target, "getTargetLevel", machine.getLevel()) instanceof ServerLevel l ? l : null, to, "cyclic");
    }

    /** Sceptre de Cyclic : tout ce qu'il peut atteindre autour du bloc visé. */
    public static boolean cyclicSwap(Object context, Object packet) {
        final int reach = 8;
        if (!(context instanceof Supplier<?> s) || !(s.get() instanceof NetworkEvent.Context c) || c.getSender() == null) {
            return true;
        }
        return DomainIndex.isEmpty() || field(packet, "pos") instanceof BlockPos pos && box(c.getSender(), pos.offset(-reach, 0, -reach), pos.offset(reach, 0, reach));
    }

    /** Le bloc d'en face est-il chez un voisin ? */
    public static boolean facesAbroad(BlockEntity machine) {
        BlockState s = machine.getBlockState();
        Direction side = s.hasProperty(BlockStateProperties.FACING) ? s.getValue(BlockStateProperties.FACING)
                : s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
        return side != null && machine.getLevel() != null && TerrainGuard.crosses(machine.getLevel(), machine.getBlockPos(), machine.getBlockPos().relative(side));
    }

    /** Les cases de cette zone où la machine a le droit d'agir. */
    public static List<BlockPos> ownOnly(BlockEntity machine, List<BlockPos> shape) {
        return DomainIndex.isEmpty() || machine.getLevel() == null || machine.getLevel().isClientSide ? shape
                : shape.stream().filter(p -> TerrainGuard.machine(machine.getLevel(), machine.getBlockPos(), p, DomainAction.BUILD, "cyclic")).toList();
    }

    /** Un robot ne dit pas de quel côté il agit : aucun des blocs qui l'entourent ne doit être interdit. */
    public static boolean around(Entity robot, DomainAction action) {
        Actor actor = null;
        for (Direction side : Direction.values()) {
            BlockPos to = robot.blockPosition().relative(side);
            if (!TerrainGuard.free(robot.level(), to)) {
                actor = actor == null ? Actor.of(robot) : actor;
                if (!TerrainGuard.allows(robot.level(), to, actor, action)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Multibloc d'Immersive Engineering, qui raisonne dans son propre repère. */
    public static boolean multiblock(Object site, BlockPos relative) {
        return DomainIndex.isEmpty() || call(site, "getRawLevel") instanceof Level level && call(site, "getAbsoluteOrigin") instanceof BlockPos home
                && call(site, "toAbsolute", relative) instanceof BlockPos to && TerrainGuard.machine(level, home, to, DomainAction.BUILD, "immersiveengineering");
    }

    // ---------------------------------------------------------------- véhicules

    /** Qui conduit ce véhicule d'Immersive Vehicles, ou qui a tiré cette balle ; {@code null} : personne. */
    @Nullable
    static Entity driver(Object vehicle) {
        Object gun = vehicle.getClass().getSimpleName().equals("EntityBullet") ? field(vehicle, "gun") : null;
        Object driver = gun != null ? field(gun, "lastController") : call(vehicle, "getController");
        return driver != null && field(driver, "entity") instanceof Entity e ? e : null;
    }

    public static boolean vehicle(Level level, Object point) {
        if (level.isClientSide || DomainIndex.isEmpty()) {
            return true;
        }
        return field(point, "x") instanceof Double x && field(point, "y") instanceof Double y && field(point, "z") instanceof Double z
                && MachineScope.allows(level, BlockPos.containing(x, y, z), DomainAction.BUILD, "mts");
    }
}
