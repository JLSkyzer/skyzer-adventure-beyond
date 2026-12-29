package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** Station de craft (S8.1) : elle assemble une grille 3 × 3 avec ce que les robots ont apporté, sous les yeux du joueur. */
public final class CraftStationBlockEntity extends WorkBlockEntity {

    /** Durée d'un assemblage en ticks, et tours faits d'un seul geste. */
    public static final int GESTURE = 30;
    private static final long PER_GESTURE = 16;

    /** Début du geste en cours, en temps de jeu ; -1 au repos. Une coupure le recommence : rien n'est encore consommé. */
    private long startedAt = -1;
    /** Dernière recette lue : la chercher parmi des milliers à chaque passage ne sert à rien. */
    @Nullable private Cards.Made made;
    @Nullable private Card<ItemKey> known;
    private long knownUntil;

    public CraftStationBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.CRAFT_STATION_BE.get(), pos, state, 9, 18);
    }

    public long startedAt() {
        return startedAt;
    }

    @Override
    public boolean suits(Card<ItemKey> card) {
        return card.grid();
    }

    @Override
    public double pace() {
        return GESTURE / (double) PER_GESTURE;
    }

    @Override
    protected boolean committed() {
        return false;
    }

    @Override
    public void work(WarehouseNet net, long now) {
        repay();
        Ticket t = ticket();
        long can = t == null ? 0 : Math.min(Math.min(PER_GESTURE, t.runs()), Lots.possible(Bins.content(input), t.card()));
        if (can <= 0) {
            start(-1);
            return;
        }
        List<ItemStack> grid = t.card().inputs().stream().map(p -> p == null ? ItemStack.EMPTY : p.key().stack(1)).toList();
        boolean done = startedAt >= 0 && now - startedAt >= GESTURE;
        if (done || !t.card().equals(known) || now >= knownUntil) { // relue avant de consommer, gardée le reste du temps
            made = Cards.craft(level, grid);
            known = t.card();
            knownUntil = now + 100;
        }
        if (made == null || !t.card().result().key().matches(made.result()) || made.result().getCount() != t.card().result().count()) {
            because(Cause.NO_RECIPE);
            start(-1);
            return;
        }
        can = Math.min(can, fits(made, can));
        if (can <= 0) {
            because(Cause.OUTPUT_FULL);
            start(-1);
            return;
        }
        because(Cause.NONE);
        if (startedAt < 0) {
            start(now);
        }
        if (now - startedAt < GESTURE) {
            return;
        }
        for (Map.Entry<ItemKey, Long> e : t.card().uses().entrySet()) {
            Bins.take(input, e.getKey(), e.getValue() * can);
        }
        Bins.put(output, ItemKey.of(made.result()), made.result().getCount() * can);
        long runs = can;
        left(made).forEach((k, n) -> Bins.put(output, k, n * runs));
        level.playSound(null, worldPosition, WarehouseSounds.CRAFT.get(), SoundSource.BLOCKS, 1F, 1F);
        finished(can);
        start(ticket() != null && ticket().runs() > 0 ? now : -1);
    }

    /** Ce qui reste d'un tour, hors ustensiles : eux ne quittent pas la grille. */
    private Map<ItemKey, Long> left(Cards.Made made) {
        Map<ItemKey, Long> m = new java.util.LinkedHashMap<>(), kept = ticket().card().kept();
        made.left().forEach(s -> m.merge(ItemKey.of(s), (long) s.getCount(), Long::sum));
        m.replaceAll((k, n) -> n - kept.getOrDefault(k, 0L));
        m.values().removeIf(n -> n <= 0);
        return m;
    }

    /** Tours dont tout ce qui sort tient dans le bac. */
    private long fits(Cards.Made made, long runs) {
        Map<ItemKey, Long> each = new java.util.LinkedHashMap<>();
        each.put(ItemKey.of(made.result()), (long) made.result().getCount());
        left(made).forEach((k, n) -> each.merge(k, n, Long::sum));
        for (long n = runs; n > 0; n--) {
            Map<ItemKey, Long> before = new java.util.LinkedHashMap<>();
            boolean ok = true;
            for (Map.Entry<ItemKey, Long> e : each.entrySet()) {
                ok &= Bins.room(output, e.getKey(), e.getValue() * n, before) == e.getValue() * n;
                before.put(e.getKey(), e.getValue() * n);
            }
            if (ok) {
                return n;
            }
        }
        return 0;
    }

    /** La lampe et le résultat dépassent du bloc. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0, .6, 0);
    }

    private void start(long at) {
        if (at != startedAt) {
            startedAt = at;
            setChanged();
            sync();
        }
    }

    @Override
    protected void saveClient(CompoundTag tag) {
        super.saveClient(tag);
        tag.putLong("Started", startedAt);
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        super.loadContent(tag);
        startedAt = tag.contains("Started") ? tag.getLong("Started") : -1;
    }
}
