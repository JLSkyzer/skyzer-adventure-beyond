package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Combat de boss (Gardiens ; repris par les mini-boss de M14 et le boss de M17) : barre de boss, vie et dégâts à
 * l'échelle du nombre de joueurs, participants et butin par participant. La vie effective est obtenue en divisant les
 * dégâts reçus : la vie vanilla plafonne à 1024.
 */
public final class GuardianFight {

    private static final Map<UUID, GuardianFight> ACTIVE = new ConcurrentHashMap<>();
    /** La barre reste visible un peu au-delà de l'arène. */
    private static final double BAR_MARGIN = 16;

    private final LivingEntity boss;
    private final FightSettings settings;
    private final ServerBossEvent bar;
    private final Participation participation = new Participation();
    private int players;
    private int peakPlayers = 1;
    @Nullable
    private DamageSource lastSource;
    private boolean over;

    public GuardianFight(LivingEntity boss, FightSettings settings) {
        this.boss = boss;
        this.settings = settings;
        this.bar = new ServerBossEvent(settings.title(), settings.color(), BossEvent.BossBarOverlay.NOTCHED_10);
        ACTIVE.put(boss.getUUID(), this);
    }

    @Nullable
    public static GuardianFight of(@Nullable Entity e) {
        if (e == null || e.level().isClientSide) {
            return null;
        }
        GuardianFight f = ACTIVE.get(e.getUUID());
        return f != null && f.boss == e ? f : null;
    }

    /** Arrêt du serveur : les combats ne survivent pas. */
    public static void clearAll() {
        ACTIVE.values().forEach(f -> f.bar.removeAllPlayers());
        ACTIVE.clear();
    }

    private static boolean fighter(ServerPlayer p) {
        return Guard.realPlayer(p) && p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    /** Toutes les 20 ticks : joueurs présents, barre de boss, progression. */
    public void tick(ServerLevel level, BlockPos center) {
        if (over) {
            return;
        }
        Vec3 c = Vec3.atCenterOf(center);
        double inside = settings.radius() * settings.radius();
        double shown = (settings.radius() + BAR_MARGIN) * (settings.radius() + BAR_MARGIN);
        int count = 0;
        Set<ServerPlayer> viewers = new LinkedHashSet<>();
        for (ServerPlayer p : level.players()) {
            if (!Guard.realPlayer(p)) {
                continue;
            }
            double d = p.distanceToSqr(c);
            if (d <= inside && fighter(p)) {
                count++;
            }
            if (d <= shown) {
                viewers.add(p);
            }
        }
        players = count;
        peakPlayers = Math.max(peakPlayers, count);
        viewers.forEach(bar::addPlayer);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) {
            if (!viewers.contains(p)) {
                bar.removePlayer(p);
            }
        }
        refreshBar();
    }

    public void refreshBar() {
        bar.setProgress(Math.max(0, Math.min(1, boss.getHealth() / boss.getMaxHealth())));
    }

    /** Joueur responsable d'un dégât : lui-même, son projectile ou son animal apprivoisé. */
    @Nullable
    private static ServerPlayer responsible(DamageSource source) {
        Entity e = source.getEntity();
        if (e instanceof Projectile pr) {
            e = pr.getOwner();
        }
        if (e instanceof OwnableEntity pet && pet.getOwner() != null) {
            e = pet.getOwner();
        }
        return e instanceof ServerPlayer p && Guard.realPlayer(p) ? p : null;
    }

    public float adjustIncomingDamage(float amount) {
        return (float) (amount / settings.scaling().hpMultiplier(players));
    }

    /** Participation : la vie réellement retirée (après armure, effets et absorption), ramenée à l'échelle. */
    public void recordDealtDamage(DamageSource source, float dealt) {
        if (over) {
            return;
        }
        lastSource = source;
        ServerPlayer p = responsible(source);
        if (p != null) {
            // le coup final ne compte que pour la vie qui restait : sinon un seul gros coup vole la victoire
            participation.recordDamage(p.getUUID(),
                    Math.min(dealt, boss.getHealth()) * settings.scaling().hpMultiplier(players));
        }
    }

    public float adjustOutgoingDamage(float amount) {
        return (float) (amount * settings.scaling().damageMultiplier(players));
    }

    public int players() {
        return players;
    }

    public ServerBossEvent bar() {
        return bar;
    }

    public Set<UUID> participants() {
        return participation.participants(boss.getMaxHealth() * settings.scaling().hpMultiplier(peakPlayers),
                settings.minDamageShare());
    }

    /** À la mort du boss : chaque participant reçoit son propre butin. Sans effet au deuxième appel. */
    public List<UUID> finish(ServerLevel level) {
        if (over) {
            return List.of();
        }
        List<UUID> rewarded = new ArrayList<>(participants());
        end();
        MinecraftServer server = level.getServer();
        for (UUID id : rewarded) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            List<ItemStack> items = new ArrayList<>();
            ResourceLocation table = settings.lootTable().apply(id);
            if (table != null) {
                items.addAll(roll(level, table, p));
            }
            items.addAll(settings.extraLoot().apply(p, level.getRandom()));
            LootDelivery.give(server, id, items, Texts.tr("guardian.mail.subject", settings.title()));
        }
        return rewarded;
    }

    private List<ItemStack> roll(ServerLevel level, ResourceLocation id, @Nullable ServerPlayer p) {
        LootTable table = level.getServer().getLootData().getLootTable(id);
        LootParams.Builder b = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, boss)
                .withParameter(LootContextParams.ORIGIN, boss.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE,
                        lastSource != null ? lastSource : level.damageSources().generic());
        if (p != null) {
            b.withParameter(LootContextParams.KILLER_ENTITY, p)
                    .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, p)
                    .withLuck(p.getLuck());
        }
        return table.getRandomItems(b.create(LootContextParamSets.ENTITY));
    }

    /** Retire la barre, aucun butin. */
    public void discard() {
        end();
    }

    private void end() {
        over = true;
        bar.removeAllPlayers();
        ACTIVE.remove(boss.getUUID(), this);
    }
}
