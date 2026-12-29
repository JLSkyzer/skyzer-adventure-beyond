package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.sort.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;

/**
 * Bloc de rangement : rack, Casier ou Rack compacteur. Aucune capability d'objets : seuls un robot ou une main le remplissent
 * et le vident.
 */
public abstract class ShelfBlockEntity extends WarehouseBlockEntity {

    /** Cases d'une façade : 0 et 1 en haut, 2 et 3 en bas. */
    public static final int SHOWN = 4;

    /** Client seulement : prévenu quand un bloc de rangement arrive, change ou disparaît. */
    private static Consumer<ShelfBlockEntity> view = be -> {};

    @Nullable private Family family;
    private boolean chosen;
    /** Quand le remplir : 1 avant les autres, -1 après. */
    private int priority;
    /** Objets que le tri a mis ici, et quand : il n'y revient pas avant un jour de jeu. */
    private final Map<ItemKey, Long> tidied = new HashMap<>();

    protected ShelfBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void setView(Consumer<ShelfBlockEntity> v) {
        view = v;
    }

    /** Lecture seule hors de ce paquet : toute modification passe par {@link #change}. */
    public abstract Shelf<ItemKey> shelf();

    /** Le palier du bloc vient de changer. */
    protected abstract void resize(RackTier tier);

    /** Cases en tout et cases prises, pour le plan. */
    public abstract int cases();

    public abstract int usedCases();

    /** Objet montré dans cette case de la façade, et combien. */
    @Nullable
    public ItemKey shownKey(int slot) {
        return null;
    }

    public long shownCount(int slot) {
        return 0;
    }

    public boolean shownLocked(int slot) {
        return false;
    }

    /** Une seule case occupe toute cette rangée de la façade. */
    public boolean wide(int slot) {
        return false;
    }

    /** Case visée : les deux moitiés d'une rangée d'une seule case sont la même. */
    public final int whole(int slot) {
        return slot >= 0 && wide(slot) ? slot & ~1 : slot;
    }

    /** Ce que la main prend en visant cette case. */
    @Nullable
    public ItemKey handKey(int slot) {
        return shownCount(slot) > 0 ? shownKey(slot) : null;
    }

    /** Côté client aussi : viser cette case prend un objet au lieu de casser le bloc. */
    public boolean canTake(int slot) {
        return handKey(slot) != null;
    }

    /** Dépôt à la main, dans cette copie : la case visée compte pour un rack. */
    public long tryHand(Shelf<ItemKey> into, int slot, ItemKey key, long n) {
        return into.insert(key, n);
    }

    protected long takeHand(int slot, ItemKey key, long n) {
        return shelf().extract(key, n);
    }

    /** Maj + clic droit, main vide : réserve ou libère. Rend la clé du message, {@code null} s'il n'y a rien à faire. */
    @Nullable
    public String toggle(int slot) {
        return null;
    }

    // --- famille du couloir ---

    @Nullable
    public Family family() {
        return family;
    }

    /** Choisie par un joueur : le tri n'y touche plus. */
    public boolean familyChosen() {
        return chosen;
    }

    public void setFamily(@Nullable Family f, boolean byPlayer) {
        if (f != family || byPlayer != chosen) {
            family = f;
            chosen = byPlayer && f != null;
            setChanged();
        }
    }

    public int priority() {
        return priority;
    }

    public void setPriority(int n) {
        if (Integer.signum(n) != priority) {
            priority = Integer.signum(n);
            setChanged();
        }
    }

    public void tidied(ItemKey key, long now) {
        tidied.put(key, now);
    }

    public boolean justTidied(ItemKey key, long now) {
        Long at = tidied.get(key);
        if (at != null && now - at >= 24_000) {
            tidied.remove(key);
            return false;
        }
        return at != null;
    }

    // --- changements ---

    private void show() {
        if (level != null && level.isClientSide) {
            view.accept(this);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        show();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        show();
    }

    protected static RackTier tier(BlockState state) {
        return state.getBlock() instanceof ShelfBlock b ? b.tier(state) : RackTier.BASE;
    }

    void refreshTier() {
        resize(tier(getBlockState()));
        redraw();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        resize(tier(state));
        show();
    }

    protected final void redraw() {
        setChanged();
        sync();
    }

    private Map<ItemKey, Long> contents() {
        Map<ItemKey, Long> m = new HashMap<>();
        shelf().each((k, n) -> m.merge(k, n, Long::sum));
        return m;
    }

    /** Toute modification du contenu : rend ce que rend {@code what}, et tient le stock de l'Entrepôt à jour. */
    protected final long change(LongSupplier what) {
        Map<ItemKey, Long> before = contents();
        long n = what.getAsLong();
        if (n == 0) {
            return 0;
        }
        redraw();
        if (level instanceof ServerLevel sl) {
            Map<ItemKey, Long> after = contents();
            Set<ItemKey> keys = new HashSet<>(before.keySet());
            keys.addAll(after.keySet());
            for (ItemKey k : keys) {
                long delta = after.getOrDefault(k, 0L) - before.getOrDefault(k, 0L);
                if (delta != 0) {
                    WarehouseService.get(sl.getServer()).stockChanged(this, k, delta);
                }
            }
        }
        return n;
    }

    public final long handInsert(int slot, ItemKey key, long n) {
        return change(() -> tryHand(shelf(), slot, key, n));
    }

    public final long handExtract(int slot, long n) {
        ItemKey key = handKey(slot);
        return key == null ? 0 : change(() -> takeHand(slot, key, n));
    }

    @Override
    public long takeable(ItemKey key) {
        return shelf().count(key);
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return shelf().copy().insert(key, wanted);
    }

    @Override
    public long move(ItemKey key, long delta) {
        return Math.abs(delta) - change(() -> delta > 0 ? shelf().insert(key, delta) : shelf().extract(key, -delta));
    }

    @Override
    public long undo(ItemKey key, long delta) {
        if (delta > 0) {
            return delta - change(() -> shelf().extract(key, delta));
        }
        return -delta - change(() -> -delta - shelf().forceInsert(key, -delta));
    }

    /** L'objet qui emporte le contenu : sans données s'il est vide, pour s'empiler. */
    public ItemStack asItem() {
        ItemStack stack = ((ShelfBlock) getBlockState().getBlock()).stack(tier(getBlockState()));
        if (!shelf().isEmpty()) {
            CompoundTag t = new CompoundTag();
            saveShelf(t);
            stack.getOrCreateTag().put("BlockEntityTag", t);
        }
        return stack;
    }

    protected final void saveShelf(CompoundTag tag) {
        saveShelf(tag, UnaryOperator.identity());
    }

    /** @param look comment écrire chaque objet : entier, ou seulement ce qui s'en voit */
    protected abstract void saveShelf(CompoundTag tag, UnaryOperator<ItemKey> look);

    /** Icône et quantité : le contenu d'une boîte rangée ici ne regarde pas ceux qui passent devant. */
    @Override
    protected void saveClient(CompoundTag tag) {
        saveShelf(tag, ItemKey::face);
    }

    protected abstract void loadShelf(CompoundTag tag);

    @Override
    protected final void saveContent(CompoundTag tag) {
        saveShelf(tag);
        if (family != null) {
            tag.putString("Family", family.id());
            tag.putBoolean("Chosen", chosen);
        }
        if (priority != 0) {
            tag.putInt("Priority", priority);
        }
    }

    @Override
    protected final void loadContent(CompoundTag tag) {
        loadShelf(tag);
        family = Family.byId(tag.getString("Family"));
        chosen = family != null && tag.getBoolean("Chosen");
        priority = Integer.signum(tag.getInt("Priority"));
        show();
    }
}
