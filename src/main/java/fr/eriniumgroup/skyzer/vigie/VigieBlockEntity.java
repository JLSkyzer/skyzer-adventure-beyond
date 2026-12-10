package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.vigie.logic.Condition;
import fr.eriniumgroup.skyzer.vigie.logic.OutputMode;
import fr.eriniumgroup.skyzer.vigie.logic.QuantityFormat;
import fr.eriniumgroup.skyzer.vigie.logic.VigieLogic;
import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Vigie : lit le stock toutes les N ticks, calcule le signal et envoie au client ce que l'écran de face affiche.
 * Aucun type AE2 ici : le réseau passe par {@link GridLink}.
 *
 * <p>Le serveur garde sur disque les réglages, le nœud de grille et le dernier signal (pas de clignotement des machines
 * au rechargement d'un chunk). Les quantités ne sont jamais écrites.
 */
public class VigieBlockEntity extends OwnedBlockEntity {

    /** Posé par {@code compat.ae2.Ae2Vigie}. */
    public static Function<VigieBlockEntity, GridLink> linkFactory;

    private static final String SETTINGS = "Settings";
    private static final String SIGNAL = "Signal";
    private static final String GRID = "Grid";
    private static final String ONLINE = "Online";
    private static final String DISABLED = "Disabled";
    private static final String COUNTS = "Counts";

    private static final long NEVER = -100_000L;

    @Nullable private GridLink link;
    private CompoundTag gridTag = new CompoundTag();
    private boolean linkStarted;
    @Nullable private StockSource testSource;

    private VigieSettings settings = VigieSettings.defaults().withInterval(VigieConfig.defaultIntervalTicks());
    private int signal;
    private boolean online;
    private boolean disabled;
    /** Une quantité par condition, puis celle de l'objet analogique ; vide hors ligne. */
    private long[] counts = new long[0];
    private boolean refresh;
    private long lastRead = NEVER;

    public VigieBlockEntity(BlockPos pos, BlockState state) {
        super(VigieContent.STOCK_WATCHER_BE.get(), pos, state);
    }

    // ---------------------------------------------------------------- état

    public VigieSettings settings() {
        return settings;
    }

    /** Réglages déjà validés par l'appelant ; relecture au pas suivant. */
    public void applySettings(VigieSettings s) {
        settings = s;
        counts = new long[0];
        refresh = true;
        lastRead = NEVER;
        setChanged();
        sync();
    }

    public int signal() {
        return signal;
    }

    public boolean online() {
        return online;
    }

    public boolean disabled() {
        return disabled;
    }

    public long[] displayCounts() {
        return counts.clone();
    }

    /** Pour les GameTests : remplace le réseau par une source choisie. Aucun code du mod ne l'appelle. */
    public void useStockSource(StockSource s) {
        testSource = s;
        refresh = true;
        lastRead = NEVER;
    }

    public StockSource stockSource() {
        if (testSource != null) {
            return testSource;
        }
        GridLink l = link();
        return l == null ? StockSource.OFFLINE : l.stock();
    }

    /** Lien réseau, créé à la demande côté serveur seulement. */
    @Nullable
    public GridLink link() {
        if (link == null && linkFactory != null && level != null && !level.isClientSide) {
            link = linkFactory.apply(this);
            link.load(gridTag);
        }
        return link;
    }

    /** Une action a changé le réseau (canal, énergie) : relire sans attendre l'intervalle. */
    public void requestRefresh() {
        refresh = true;
    }

    // ---------------------------------------------------------------- pas

    public static void serverTick(Level level, BlockPos pos, BlockState state, VigieBlockEntity be) {
        if (!be.linkStarted) {
            be.linkStarted = true;
            GridLink l = be.link();
            if (l != null) {
                l.onFirstTick(be);
            }
        }
        be.step(level.getGameTime());
    }

    /** Un pas à l'instant {@code now} (en ticks) : ne lit le stock qu'une fois par intervalle. */
    public void step(long now) {
        if (!VigieConfig.enabled()) {
            if (!disabled) {
                disable();
            }
            return;
        }
        if (disabled) {
            disabled = false;
            refresh = true;
            lastRead = NEVER;
            sync();
        }
        int floor = VigieConfig.minIntervalTicks();
        int interval = Math.max(floor, Math.min(settings.intervalTicks(), VigieSettings.MAX_INTERVAL_TICKS));
        // relecture anticipée (réglage ou réseau changé), jamais plus souvent que le plancher
        boolean early = refresh && now - lastRead >= Math.min(floor, interval);
        // une source qui ne change pas de phase n'est interrogée qu'à son tour
        StockSource source = stockSource();
        int phase = source.phase();
        if (!early && Math.floorMod(now + (phase < 0 ? worldPosition.hashCode() : phase), interval) != 0) {
            return;
        }
        lastRead = now;
        if (source.booting()) {
            refresh = true; // réessayer sans attendre un intervalle entier
            return;
        }
        refresh = false;
        read(source);
    }

    private void read(StockSource source) {
        if (!source.online()) {
            apply(0, false, new long[0]);
            return;
        }
        Map<WatchedItem, Long> memo = new HashMap<>();
        for (Condition c : settings.conditions()) {
            memo.computeIfAbsent(c.item(), source::count);
        }
        boolean analog = settings.mode() == OutputMode.ANALOG && settings.analogItem().isPresent();
        if (analog) {
            memo.computeIfAbsent(settings.analogItem().get(), source::count);
        }
        int n = settings.conditions().size();
        long[] read = new long[n + (analog ? 1 : 0)];
        for (int i = 0; i < n; i++) {
            read[i] = memo.get(settings.conditions().get(i).item());
        }
        if (analog) {
            read[n] = memo.get(settings.analogItem().get());
        }
        apply(VigieLogic.signal(settings, memo::get), true, read);
    }

    private void apply(int newSignal, boolean nowOnline, long[] read) {
        boolean signalChanged = newSignal != signal;
        boolean stateChanged = signalChanged || nowOnline != online;
        // l'écran de face n'affiche que des quantités abrégées : le client n'est prévenu que si l'affichage change
        boolean faceChanged = stateChanged || !sameDisplay(counts, read);
        boolean pageChanged = stateChanged || !Arrays.equals(counts, read);
        signal = newSignal;
        online = nowOnline;
        counts = read;
        if (signalChanged) {
            setChanged();
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
        if (faceChanged) {
            sync();
        }
        if (pageChanged) {
            VigieHandlers.pushLive(this);
        }
    }

    private static boolean sameDisplay(long[] a, long[] b) {
        if (a.length != b.length) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i] && !QuantityFormat.compact(a[i]).equals(QuantityFormat.compact(b[i]))) {
                return false;
            }
        }
        return true;
    }

    private void disable() {
        disabled = true;
        online = false;
        counts = new long[0];
        if (signal != 0) {
            signal = 0;
            setChanged();
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
        sync();
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---------------------------------------------------------------- cycle de vie

    @Override
    public void setOwner(ServerPlayer p) {
        super.setOwner(p);
        GridLink l = link();
        if (l != null) {
            l.setOwner(p);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (link != null) {
            link.onRemoved();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (link != null) {
            link.onUnload();
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (!remove) {
            GridLink l = link();
            if (l != null) {
                LazyOptional<T> found = l.capability(cap, side);
                if (found.isPresent()) {
                    return found;
                }
            }
        }
        return super.getCapability(cap, side);
    }

    // ---------------------------------------------------------------- sauvegarde et synchronisation

    /** Réglages en NBT, ou rien s'ils sont ceux d'une Vigie neuve (les objets démontés s'empilent alors). */
    CompoundTag settingsTag() {
        CompoundTag out = new CompoundTag();
        if (!settings.equals(VigieSettings.defaults().withInterval(VigieConfig.defaultIntervalTicks()))) {
            writeSettings(out);
        }
        return out;
    }

    private void writeSettings(CompoundTag tag) {
        VigieSettings.CODEC.encodeStart(NbtOps.INSTANCE, settings).result().ifPresent(t -> tag.put(SETTINGS, t));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeSettings(tag);
        tag.putInt(SIGNAL, signal);
        // par-dessus ce qui a été relu : un nœud pas encore créé n'écrit rien et ne doit pas effacer son propriétaire
        CompoundTag grid = gridTag.copy();
        if (link != null) {
            link.save(grid);
        }
        tag.put(GRID, grid);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // des réglages illisibles ou hors bornes (objet forgé en créatif) sont remplacés par ceux d'une Vigie neuve
        settings = (tag.contains(SETTINGS)
                ? VigieSettings.CODEC.parse(NbtOps.INSTANCE, tag.get(SETTINGS)).result()
                : java.util.Optional.<VigieSettings>empty())
                .filter(VigieSettings::withinHardLimits)
                .orElseGet(() -> VigieSettings.defaults().withInterval(VigieConfig.defaultIntervalTicks()));
        signal = Math.max(0, Math.min(15, tag.getInt(SIGNAL)));
        online = tag.getBoolean(ONLINE);
        disabled = tag.getBoolean(DISABLED);
        counts = tag.getLongArray(COUNTS);
        gridTag = tag.getCompound(GRID).copy();
        if (link != null) {
            link.load(gridTag);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        writeSettings(t);
        t.putInt(SIGNAL, signal);
        t.putBoolean(ONLINE, online);
        t.putBoolean(DISABLED, disabled);
        t.putLongArray(COUNTS, counts);
        return t;
    }
}
