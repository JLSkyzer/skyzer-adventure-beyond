package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAccess;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.BonemealEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;


/**
 * Le terrain côté événements Forge. En priorité haute : plusieurs mods agissent eux-mêmes dans ces événements, il faut
 * avoir refusé avant eux. Feu, liquides et machines sans événement passent par des mixins, vers la même porte.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class GuardEvents {

    /** Une créature abîme aussi ce qui l'entoure : on regarde le Domaine le plus proche. */
    private static final int GRIEF_REACH = 4;
    /** Un objet utilisé en l'air vise au plus loin ce que la main atteint. */
    private static final double USE_REACH = 5;

    private GuardEvents() {}

    /** Un rack plein part avec son contenu : le casser, c'est le prendre. */
    private static boolean mayEmpty(ServerPlayer p, BlockPos pos) {
        return !(p.level().getBlockEntity(pos) instanceof ShelfBlockEntity rack) || rack.shelf().isEmpty() || WarehouseAccess.check(p, rack, WarehouseRight.TAKE);
    }

    // ---------------------------------------------------------------- construire

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof Level level && !TerrainGuard.free(level, e.getPos()) && !TerrainGuard.checkBreak(level, e.getPos(), e.getPlayer())
                || e.getPlayer() instanceof ServerPlayer p && !mayEmpty(p, e.getPos())) {
            e.setCanceled(true);
        }
    }

    /** Le coffre est vraiment cassé : son verrou s'en va avec lui. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBroken(BlockEvent.BreakEvent e) {
        Domain d = e.getLevel() instanceof ServerLevel level ? DomainIndex.at(level.dimension(), e.getPos()) : null;
        if (d != null && d.lockAt(e.getPos()) != null) {
            DomainService.get(((ServerLevel) e.getLevel()).getServer()).lockGone(d, e.getPos());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof Level level) || level.isClientSide) {
            return;
        }
        boolean ok = mayPlace(level, e.getPos(), e.getEntity());
        if (ok && e instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var snap : multi.getReplacedBlockSnapshots()) {
                ok &= mayPlace(level, snap.getPos(), e.getEntity());
            }
        }
        if (!ok) {
            e.setCanceled(true);
        }
    }

    private static boolean mayPlace(Level level, BlockPos pos, Entity by) {
        if (touchesLock(level, pos, by)) {
            return false;
        }
        if (!TerrainGuard.free(level, pos)) {
            return by != null && tolerated(by, pos)
                    || TerrainGuard.check(level, pos, by, DomainAction.BUILD) && (!DomainIndex.tenants() || touchesForeignInventory(level, pos, by) == null);
        }
        return touchesForeignInventory(level, pos, by) == null;
    }

    /** Entonnoir, tuyau, second coffre ou rail contre un coffre verrouillé : seul celui qui l'ouvre peut les poser. */
    private static boolean touchesLock(Level level, BlockPos pos, Entity by) {
        if (DomainIndex.isEmpty()) {
            return false;
        }
        BlockState placed = level.getBlockState(pos);
        Actor actor = null;
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            Domain d = DomainIndex.at(level.dimension(), next);
            if (d == null || d.lockAt(next) == null || d.tenancy(next) != null || !placed.hasBlockEntity() && !(placed.getBlock() instanceof BaseRailBlock)) {
                continue;
            }
            actor = actor == null ? Actor.of(by) : actor;
            if (actor.id() != null && !DomainAccess.unlocked(d, actor.id(), next) && !(actor.player() != null && DomainBypass.active(actor.player()))) {
                if (actor.player() != null) {
                    actor.player().displayClientMessage(Texts.tr("domain.denied.locked_beside"), true);
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Hors du Domaine, ou de l'autre côté d'une Parcelle, mais au contact d'un de ses conteneurs : un entonnoir ou un tuyau posé là le viderait (E5.3).
     *
     * @return le conteneur en cause ; {@code null} s'il n'y en a pas, ou si l'auteur y a droit
     */
    private static BlockPos touchesForeignInventory(Level level, BlockPos pos, Entity by) {
        if (DomainIndex.isEmpty()) {
            return null;
        }
        int x = pos.getX() & 15, z = pos.getZ() & 15;
        if (!DomainIndex.tenants() && x > 0 && x < 15 && z > 0 && z < 15) {
            return null; // un Domaine est fait de chunks entiers, une Parcelle non
        }
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (TerrainGuard.crosses(level, pos, next) && DomainIndex.at(level.dimension(), next) != null && level.hasChunkAt(next) && holds(level, next, side.getOpposite())
                    && !TerrainGuard.check(level, next, by, DomainAction.CONTAINER)) {
                return next;
            }
        }
        return null;
    }

    /** Objets, liquide ou énergie : ce qu'un tuyau ou un câble posé à côté pourrait vider. */
    private static boolean holds(Level level, BlockPos pos, Direction side) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && (holdsItems(level, pos, side) || be.getCapability(ForgeCapabilities.FLUID_HANDLER, side).isPresent()
                || be.getCapability(ForgeCapabilities.FLUID_HANDLER, null).isPresent() || be.getCapability(ForgeCapabilities.ENERGY, side).isPresent()
                || be.getCapability(ForgeCapabilities.ENERGY, null).isPresent());
    }

    static boolean holdsItems(Level level, BlockPos pos, Direction side) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && (be instanceof Container || be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent()
                || be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).isPresent());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onToolModification(BlockEvent.BlockToolModificationEvent e) {
        // sans joueur, c'est une machine : le passage de frontière est contrôlé chez elle
        if (!e.isSimulated() && e.getLevel() instanceof Level level && e.getPlayer() != null && !TerrainGuard.free(level, e.getPos())
                && !TerrainGuard.check(level, e.getPos(), e.getPlayer(), DomainAction.BUILD)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent e) {
        if (e.getLevel() instanceof Level level && !TerrainGuard.free(level, e.getPos())
                && !TerrainGuard.allows(level, e.getPos(), Actor.of(e.getEntity()), DomainAction.BUILD)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFillBucket(FillBucketEvent e) {
        if (e.getTarget() instanceof BlockHitResult b && b.getType() != HitResult.Type.MISS
                && !(TerrainGuard.check(e.getLevel(), b.getBlockPos(), e.getEntity(), DomainAction.BUILD)
                && TerrainGuard.check(e.getLevel(), b.getBlockPos().relative(b.getDirection()), e.getEntity(), DomainAction.BUILD))) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBonemeal(BonemealEvent e) {
        if (e.getEntity() != null && !TerrainGuard.check(e.getLevel(), e.getPos(), e.getEntity(), DomainAction.BUILD)) {
            e.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- créatures

    /** Créature tolérée chez elle : le villageois qui moissonne, le mouton qui broute. */
    private static boolean tolerated(Entity e, BlockPos pos) {
        return !(e instanceof Player) && e.getType().is(DomainTags.MAY_GRIEF) && !TerrainGuard.noBuild(e.level(), pos)
                && !TerrainGuard.crosses(e.level(), e.blockPosition(), pos);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDestroy(LivingDestroyBlockEvent e) {
        Level level = e.getEntity().level();
        if (!TerrainGuard.free(level, e.getPos()) && !tolerated(e.getEntity(), e.getPos()) && !TerrainGuard.check(level, e.getPos(), e.getEntity(), DomainAction.BUILD)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMobGriefing(EntityMobGriefingEvent e) {
        Entity mob = e.getEntity();
        if (mob != null && !mob.level().isClientSide && stopped(mob)) {
            e.setResult(Event.Result.DENY);
        }
    }

    /** La règle {@code mobGriefing} vaut non pendant le tour de cette créature. */
    public static boolean mobStoppedHere() {
        Entity mob = MachineScope.acting();
        return mob != null && !(mob instanceof Player) && stopped(mob);
    }

    /** Une créature d'un mod change ce bloc sans rien demander. Hors du tour d'une entité, c'est un bloc ou un joueur : gardés ailleurs. */
    public static boolean mobMayChange(LevelAccessor accessor, BlockPos pos) {
        Entity mob = MachineScope.acting();
        return mob == null || !(accessor instanceof Level level) || TerrainGuard.free(level, pos) || tolerated(mob, pos)
                || TerrainGuard.allows(level, pos, Actor.of(mob), DomainAction.BUILD);
    }

    private static boolean stopped(Entity mob) {
        Level level = mob.level();
        BlockPos at = mob.blockPosition();
        Actor actor = null;
        for (int dx = -GRIEF_REACH; dx <= GRIEF_REACH; dx += GRIEF_REACH) {
            for (int dz = -GRIEF_REACH; dz <= GRIEF_REACH; dz += GRIEF_REACH) {
                BlockPos p = at.offset(dx, 0, dz);
                if (TerrainGuard.free(level, p) || tolerated(mob, p)) {
                    continue;
                }
                actor = actor == null ? Actor.of(mob) : actor;
                if (!TerrainGuard.allows(level, p, actor, DomainAction.BUILD)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- pistons et explosions

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPiston(PistonEvent.Pre e) {
        PistonStructureResolver helper = e.getStructureHelper();
        if (!(e.getLevel() instanceof Level level) || level.isClientSide || helper == null || !helper.resolve()) {
            return;
        }
        // en rétractation, les blocs reviennent vers le piston
        Direction way = e.getPistonMoveType().isExtend ? e.getDirection() : e.getDirection().getOpposite();
        if (!pistonAllowed(level, e.getPos(), helper, way)) {
            e.setCanceled(true);
        }
    }

    /** @param moves structure déjà calculée ; {@code way} : sens dans lequel les blocs avancent */
    public static boolean pistonAllowed(Level level, BlockPos piston, PistonStructureResolver moves, Direction way) {
        return level.isClientSide || moves.getToPush().stream().allMatch(p -> pistonMay(level, piston, p) && pistonMay(level, piston, p.relative(way)))
                && moves.getToDestroy().stream().allMatch(p -> pistonMay(level, piston, p));
    }

    private static boolean pistonMay(Level level, BlockPos piston, BlockPos moved) {
        if (TerrainGuard.noBuild(level, moved)) {
            return false; // dans une zone du serveur ou une arène, aucun piston ne bouge rien
        }
        return !TerrainGuard.crosses(level, piston, moved);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDetonate(ExplosionEvent.Detonate e) {
        Level level = e.getLevel();
        if (level.isClientSide) {
            return;
        }
        e.getAffectedBlocks().removeIf(p -> ArenaGuard.protects(level, p));
        if (DomainIndex.isEmpty()) {
            return;
        }
        Entity cause = e.getExplosion().getDirectSourceEntity() != null ? e.getExplosion().getDirectSourceEntity() : e.getExplosion().getIndirectSourceEntity();
        Actor actor = e.getExplosion().getIndirectSourceEntity() instanceof Player p ? Actor.of(p) : Actor.of(cause);
        e.getAffectedBlocks().removeIf(p -> DomainIndex.at(level.dimension(), p) != null && !TerrainGuard.allows(level, p, actor, DomainAction.BUILD));
        // les êtres vivants passent par LivingAttackEvent ; cadres, supports et wagons n'ont que cette porte
        e.getAffectedEntities().removeIf(t -> furniture(t) && DomainIndex.at(level.dimension(), t.blockPosition()) != null
                && !TerrainGuard.allows(level, t.blockPosition(), actor, DomainAction.ENTITY));
    }

    private static boolean furniture(Entity e) {
        return e instanceof ArmorStand || !(e instanceof LivingEntity) && !(e instanceof ItemEntity) && !(e instanceof Projectile);
    }

    // ---------------------------------------------------------------- interagir

    /** Blocs qui répondent au clic : pour les autres, on refuse sans message. */
    private static boolean responds(Level level, BlockPos pos, BlockState s) {
        return s.hasBlockEntity() || s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock
                || s.getBlock() instanceof LeverBlock || s.getBlock() instanceof ButtonBlock || s.getMenuProvider(level, pos) != null;
    }

    /** Droit demandé pour toucher ce bloc ; {@code null} : ouvert à tous. */
    private static DomainAction actionFor(Level level, BlockPos pos, BlockState s, Direction side) {
        if (s.getBlock() instanceof ProtectedBlock) {
            return null; // Borne, Étal, Relais : ils ont leurs propres règles (E5.5)
        }
        if (s.is(DomainTags.NEVER_INTERACT)) {
            return DomainAction.BUILD;
        }
        if (s.is(DomainTags.ALWAYS_INTERACT)) {
            return null;
        }
        return holdsItems(level, pos, side) || s.getMenuProvider(level, pos) != null ? DomainAction.CONTAINER : DomainAction.INTERACT;
    }

    private static boolean harmless(ItemStack stack) {
        return stack.isEmpty() || stack.isEdible() || stack.is(DomainTags.ALWAYS_USE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        Level level = e.getLevel();
        if (level.isClientSide || DomainIndex.isEmpty()) {
            return;
        }
        BlockPos pos = e.getPos();
        BlockPos beside = e.getFace() == null ? pos : pos.relative(e.getFace());
        boolean here = DomainIndex.at(level.dimension(), pos) != null;
        boolean there = DomainIndex.at(level.dimension(), beside) != null;
        if (!here && !there) {
            return;
        }
        Actor actor = Actor.of(e.getEntity());
        BlockState state = level.getBlockState(pos);
        DomainAction needed = here ? actionFor(level, pos, state, e.getFace()) : null;
        boolean block = needed == null || TerrainGuard.allows(level, pos, actor, needed);
        ItemStack stack = e.getItemStack();
        // un bloc se pose contre le mur d'autrui : c'est la case visée qui compte, et la pose est contrôlée à part
        boolean item = harmless(stack) || stack.getItem() instanceof BlockItem && !there
                || (!here || TerrainGuard.allows(level, pos, actor, DomainAction.BUILD)) && (!there || TerrainGuard.allows(level, beside, actor, DomainAction.BUILD));
        if (block && item) {
            if (needed == DomainAction.CONTAINER && actor.player() != null) {
                OpenContainers.opened(actor.player(), pos);
            }
            return;
        }
        if (!item) {
            e.setUseItem(Event.Result.DENY);
        }
        if (!block) {
            e.setUseBlock(Event.Result.DENY);
            if (!item || stack.isEmpty()) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.FAIL);
            }
        }
        if (actor.player() != null && e.getHand() == InteractionHand.MAIN_HAND) {
            if (!block && responds(level, pos, state)) {
                TerrainGuard.deny(actor.player(), level, pos, needed);
            } else if (!item && !responds(level, pos, state)) {
                TerrainGuard.deny(actor.player(), level, there ? beside : pos, DomainAction.BUILD);
            }
            resync(actor.player());
        }
    }

    /** Le client a déjà joué le geste refusé : on lui rend son vrai inventaire. */
    private static void resync(ServerPlayer p) {
        p.containerMenu.sendAllDataToRemote();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        Level level = e.getLevel();
        if (level.isClientSide || DomainIndex.isEmpty() || !e.getItemStack().is(DomainTags.GUARDED_ITEMS)) {
            return;
        }
        Entity by = e.getEntity();
        HitResult aim = by.pick(USE_REACH, 1, true);
        BlockPos target = aim.getType() == HitResult.Type.BLOCK ? ((BlockHitResult) aim).getBlockPos() : BlockPos.containing(aim.getLocation());
        if (!TerrainGuard.check(level, by.blockPosition(), by, DomainAction.ITEM) || !TerrainGuard.check(level, target, by, DomainAction.ITEM)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            if (by instanceof ServerPlayer p && Guard.realPlayer(p)) {
                resync(p);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) {
        Level level = e.getLevel();
        if (level.isClientSide || DomainIndex.at(level.dimension(), e.getPos()) == null || level.getBlockState(e.getPos()).getBlock() instanceof ProtectedBlock) {
            return;
        }
        if (level.getBlockState(e.getPos()).getBlock() instanceof HandPicked h && h.picks(e.getEntity(), e.getPos())) {
            return;
        }
        if (!TerrainGuard.checkBreak(level, e.getPos(), e.getEntity())) {
            e.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- entités

    /** Entités que chacun peut toucher : la sienne, son cadavre, un train, nos personnages. */
    private static boolean open(Entity target, Actor by) {
        if (target instanceof Player || target.getType().is(DomainTags.ENTITY_INTERACT)
                || BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace().equals(SkyzerBeyond.MOD_ID)) {
            return true;
        }
        return by.id() != null && (target instanceof OwnableEntity o && by.id().equals(o.getOwnerUUID()) || OwnCorpse.isOwn(target, by.id()));
    }

    /** Peut-on abîmer cette entité ? Pour les armes dont les dégâts ne passent pas par les événements du jeu. */
    public static boolean mayHurt(Entity target, Entity by) {
        return target.level().isClientSide || !guarded(target) || open(target, Actor.of(by))
                || TerrainGuard.check(target.level(), target.blockPosition(), by, DomainAction.ENTITY);
    }

    private static boolean mayTouch(Entity target, Entity by) {
        if (target.level().isClientSide || DomainIndex.at(target.level().dimension(), target.blockPosition()) == null || open(target, Actor.of(by))) {
            return true;
        }
        return TerrainGuard.check(target.level(), target.blockPosition(), by,
                target instanceof Container || target.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent() && !(target instanceof LivingEntity)
                        ? DomainAction.CONTAINER : DomainAction.ENTITY);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (!mayTouch(e.getTarget(), e.getEntity())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteractAt(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!mayTouch(e.getTarget(), e.getEntity())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** Joueurs et monstres ne sont pas gardés ici, sauf un monstre nommé : quelqu'un l'élève. Tout le reste l'est. */
    private static boolean guarded(Entity target) {
        return !(target instanceof Player) && (!(target instanceof Enemy) || target.hasCustomName()) && DomainIndex.at(target.level().dimension(), target.blockPosition()) != null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttackEntity(AttackEntityEvent e) {
        Entity target = e.getTarget();
        if (!target.level().isClientSide && guarded(target) && !hunting(target, e.getEntity()) && !open(target, Actor.of(e.getEntity()))
                && !TerrainGuard.check(target.level(), target.blockPosition(), e.getEntity(), DomainAction.ENTITY)) {
            e.setCanceled(true);
        }
    }

    /** Un monstre nommé qui s'en prend à ce joueur : il a le droit de se défendre. */
    private static boolean hunting(Entity target, Entity by) {
        return target instanceof Enemy && target instanceof Mob m && by != null && m.getTarget() == by;
    }

    /** Vrai si cet effet néfaste d'un étranger est refusé à cette créature (appelé par le mixin de {@code LivingEntity.addEffect}). */
    public static boolean blocksEffect(LivingEntity victim, MobEffectInstance effect, @Nullable Entity source) {
        if (source == null || victim.level().isClientSide || DomainIndex.isEmpty() || effect.getEffect().getCategory() != MobEffectCategory.HARMFUL
                || !guarded(victim) || hunting(victim, source)) {
            return false;
        }
        Actor actor = Actor.of(source);
        return !(source instanceof LivingEntity && actor.id() == null && !(source instanceof Player)) && !mayHurt(victim, source);
    }

    /** L'éclair d'un trident frappe au nom de celui qui l'a lancé. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLightning(EntityStruckByLightningEvent e) {
        ServerPlayer by = e.getLightning().getCause();
        if (by != null && !mayHurt(e.getEntity(), by)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent e) {
        LivingEntity victim = e.getEntity();
        Entity direct = e.getSource().getDirectEntity();
        Entity cause = e.getSource().getEntity() != null ? e.getSource().getEntity() : direct;
        if (victim.level().isClientSide || cause == null || !guarded(victim) || hunting(victim, cause)) {
            return;
        }
        Actor actor = Actor.of(cause);
        // un loup qui chasse, un zombie contre un villageois : la nature suit son cours
        if (cause instanceof LivingEntity && actor.id() == null && !(cause instanceof Player) || open(victim, actor)) {
            return;
        }
        if (!TerrainGuard.check(victim.level(), victim.blockPosition(), cause, DomainAction.ENTITY)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onProjectileImpact(ProjectileImpactEvent e) {
        Projectile shot = e.getProjectile();
        Level level = shot.level();
        if (level.isClientSide || DomainIndex.isEmpty() || shot.getOwner() instanceof LivingEntity mob && !(mob instanceof Player) && Actor.of(mob).id() == null) {
            return;
        }
        HitResult hit = e.getRayTraceResult();
        BlockPos at = BlockPos.containing(hit.getLocation());
        boolean refused = false;
        if (hit instanceof EntityHitResult h && furniture(h.getEntity()) && guarded(h.getEntity())) {
            refused = !open(h.getEntity(), Actor.of(shot)) && !TerrainGuard.check(level, h.getEntity().blockPosition(), shot, DomainAction.ENTITY);
        }
        // potions, œufs, boules de neige et de feu ; la perle ne fait que déplacer son lanceur
        if (!refused && (shot instanceof ThrowableItemProjectile && !(shot instanceof ThrownEnderpearl) || shot instanceof AbstractHurtingProjectile) && DomainIndex.at(level.dimension(), at) != null) {
            refused = !TerrainGuard.check(level, at, shot, DomainAction.ITEM);
            if (refused) {
                shot.discard();
            }
        }
        if (refused) {
            e.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- origine et ménage

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        // l'éclair met le feu là où il tombe : chez autrui, il ne tombe pas
        if (e.getEntity() instanceof LightningBolt bolt && bolt.getCause() != null && DomainIndex.at(e.getLevel().dimension(), bolt.blockPosition()) != null
                && !TerrainGuard.check(e.getLevel(), bolt.blockPosition(), bolt.getCause(), DomainAction.ITEM)) {
            e.setCanceled(true);
            return;
        }
        if (!e.loadedFromDisk() && !DomainIndex.isEmpty() && e.getLevel() instanceof ServerLevel && !(e.getEntity() instanceof ItemEntity)) {
            Actor.markOrigin(e.getEntity());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        DomainBypass.forget(e.getEntity().getUUID());
        OpenContainers.forget(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        DomainBypass.clear();
        OpenContainers.clear();
        GuardLog.clear();
    }

    @SubscribeEvent
    public static void onFluidPlace(BlockEvent.FluidPlaceBlockEvent e) {
        if (e.getLevel() instanceof Level level && TerrainGuard.crosses(level, e.getLiquidPos(), e.getPos())) {
            e.setNewState(e.getOriginalState());
        }
    }
}
