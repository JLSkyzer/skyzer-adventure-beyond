package fr.eriniumgroup.skyzer.world.companion;

import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.FaunaAnimations;
import fr.eriniumgroup.skyzer.world.fauna.FaunaConfig;
import fr.eriniumgroup.skyzer.world.mount.MountConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Va chercher un objet au sol près du maître et le lui fait ramasser par la règle vanilla
 * ({@code ItemEntity.playerTouch} : délai, destinataire, événement Forge) : ce qui ne rentre pas reste au sol. Les
 * objets que le maître a jetés lui-même sont laissés (il veut peut-être les donner).
 */
public class GleanGoal extends Goal {

    private static final int GIVE_UP_TICKS = 100;
    private static final int IGNORE_TICKS = 600;
    private static final int MAX_IGNORED = 32;

    private final Gleaner gleaner;
    private final TickThrottle scan = new TickThrottle(20);
    /** Objets abandonnés (inaccessibles ou refusés), pour un moment. Borné. */
    private final Map<Integer, Long> ignored = new LinkedHashMap<>();
    @Nullable
    private ItemEntity target;
    private int age;

    public GleanGoal(Gleaner gleaner) {
        this.gleaner = gleaner;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Le maître en état de recevoir : en ligne, vivant, dans la même dimension et assez près. */
    @Nullable
    private ServerPlayer owner() {
        if (!gleaner.isTame() || gleaner.isOrderedToSit() || !(gleaner.getOwner() instanceof ServerPlayer p)
                || !p.isAlive() || p.isSpectator() || p.level() != gleaner.level()) {
            return null;
        }
        double max = FaunaConfig.read(MountConfig.MAX_OWNER_DISTANCE, 24);
        return gleaner.distanceToSqr(p) <= max * max ? p : null;
    }

    private static boolean room(Inventory inventory, ItemEntity item) {
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(item.getItem()) >= 0;
    }

    @Override
    public boolean canUse() {
        if (!scan.ready(gleaner.level().getGameTime())) {
            return false;
        }
        ServerPlayer owner = owner();
        if (owner == null) {
            return false;
        }
        long now = gleaner.level().getGameTime();
        ignored.values().removeIf(until -> until <= now);
        double radius = FaunaConfig.read(MountConfig.PICKUP_RADIUS, 6);
        target = null;
        double best = radius * radius;
        for (ItemEntity item : gleaner.level().getEntitiesOfClass(ItemEntity.class,
                owner.getBoundingBox().inflate(radius), i -> i.isAlive() && !i.hasPickUpDelay()
                        && i.getOwner() != owner && !ignored.containsKey(i.getId()))) {
            double d = item.distanceToSqr(owner);
            if (d <= best && room(owner.getInventory(), item)) {
                best = d;
                target = item;
            }
        }
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive() && owner() != null && age < GIVE_UP_TICKS;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        age = 0;
    }

    @Override
    public void tick() {
        ServerPlayer owner = owner();
        if (target == null || owner == null) {
            return;
        }
        age++;
        gleaner.getLookControl().setLookAt(target);
        if (gleaner.distanceToSqr(target) > 2.25) {
            gleaner.getMoveControl().setWantedPosition(target.getX(), target.getY() + 0.2, target.getZ(), 1.2);
            return;
        }
        gleaner.triggerAnim(FaunaAnimations.ACTION, "grab");
        target.playerTouch(owner);
        if (target.isAlive()) {
            ignore(target);
        }
        target = null;
    }

    @Override
    public void stop() {
        if (target != null && target.isAlive() && age >= GIVE_UP_TICKS) {
            ignore(target);
        }
        target = null;
    }

    private void ignore(ItemEntity item) {
        if (ignored.size() >= MAX_IGNORED) {
            ignored.remove(ignored.keySet().iterator().next());
        }
        ignored.put(item.getId(), gleaner.level().getGameTime() + IGNORE_TICKS);
    }
}
