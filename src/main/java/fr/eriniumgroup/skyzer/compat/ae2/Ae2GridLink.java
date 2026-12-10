package fr.eriniumgroup.skyzer.compat.ae2;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.capabilities.Capabilities;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolver;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.vigie.GridLink;
import fr.eriniumgroup.skyzer.vigie.StockSource;
import fr.eriniumgroup.skyzer.vigie.VigieBlock;
import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import fr.eriniumgroup.skyzer.vigie.VigieConfig;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import fr.eriniumgroup.skyzer.vigie.logic.NetworkAccess;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Nœud de grille d'une Vigie : 1 canal, exposé sur les cinq faces sans écran. La block entity ne l'implémente pas :
 * AE2 la reconnaît par la capability {@code IN_WORLD_GRID_NODE_HOST}.
 */
final class Ae2GridLink implements GridLink, IInWorldGridNodeHost, IGridNodeListener<Ae2GridLink> {

    /** Après la création du nœud, un réseau chargé met quelques ticks à retrouver énergie et canaux. */
    private static final long SETTLE_TICKS = 40;
    private static final long ACCESS_TTL_TICKS = 40;

    private final VigieBlockEntity be;
    private final IManagedGridNode node;
    private final StockSource stock = new Ae2StockSource(this);
    private LazyOptional<IInWorldGridNodeHost> host = LazyOptional.of(() -> this);
    private long createdAt = -1;
    /** Un nœud détruit ne se recrée pas : la block entity rechargée a son propre lien. */
    private boolean destroyed;
    private IGrid checkedGrid;
    private int checkedSize;
    private long checkedAt;
    private boolean allowed;

    Ae2GridLink(VigieBlockEntity be) {
        this.be = be;
        this.node = GridHelper.createManagedNode(this, this)
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .setInWorldNode(true)
                .setTagName("vigie")
                .setIdlePowerUsage(VigieConfig.idlePowerAE())
                .setVisualRepresentation(VigieContent.STOCK_WATCHER_ITEM.get())
                .setExposedOnSides(exposedSides(be));
    }

    private static Set<Direction> exposedSides(VigieBlockEntity be) {
        Set<Direction> sides = EnumSet.allOf(Direction.class);
        if (be.getBlockState().hasProperty(VigieBlock.FACING)) {
            sides.remove(be.getBlockState().getValue(VigieBlock.FACING));
        }
        return sides;
    }

    IManagedGridNode node() {
        return node;
    }

    @Nullable
    IGrid grid() {
        return node.getGrid();
    }

    /** Vrai tant que le réseau démarre : la Vigie garde alors sa sortie au lieu de clignoter. */
    boolean booting() {
        if (!node.isReady() || be.getLevel() == null) {
            return true;
        }
        if (node.isActive()) {
            return false;
        }
        return (node.isPowered() && !node.hasGridBooted()) || be.getLevel().getGameTime() - createdAt < SETTLE_TICKS;
    }

    /**
     * Le propriétaire de la Vigie a-t-il le droit de lire ce réseau ({@link NetworkAccess}) ? Gardé en cache tant que le
     * réseau ne change pas, deux secondes au plus (changement d'équipe).
     */
    boolean readable() {
        IGrid grid = grid();
        if (grid == null || be.getLevel() == null) {
            return false;
        }
        long now = be.getLevel().getGameTime();
        if (grid != checkedGrid || grid.size() != checkedSize || now < checkedAt || now - checkedAt >= ACCESS_TTL_TICKS) {
            checkedGrid = grid;
            checkedSize = grid.size();
            checkedAt = now;
            allowed = check(grid);
        }
        return allowed;
    }

    private boolean check(IGrid grid) {
        List<UUID> controllers = new ArrayList<>();
        List<UUID> nodes = new ArrayList<>();
        for (IGridNode n : grid.getNodes()) {
            if (n.getOwner() instanceof Ae2GridLink) {
                continue;
            }
            UUID owner = n.getOwningPlayerProfileId();
            nodes.add(owner);
            if (n.getOwner() instanceof ControllerBlockEntity) {
                controllers.add(owner);
            }
        }
        TeamResolver teams = TeamResolvers.active();
        return NetworkAccess.allowed(be.owner(), controllers, nodes, (a, b) -> teams.teamOf(a).equals(teams.teamOf(b)));
    }

    @Override
    public void onFirstTick(VigieBlockEntity vigie) {
        GridHelper.onFirstTick(vigie, v -> {
            if (!destroyed && !v.isRemoved() && v.getLevel() != null && !node.isReady()) {
                createdAt = v.getLevel().getGameTime();
                node.setExposedOnSides(exposedSides(v));
                node.create(v.getLevel(), v.getBlockPos());
            }
        });
    }

    @Override
    public void onUnload() {
        destroy();
    }

    @Override
    public void onRemoved() {
        destroy();
    }

    private void destroy() {
        destroyed = true;
        node.destroy();
        host.invalidate();
    }

    @Override
    public void save(CompoundTag tag) {
        node.saveToNBT(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        if (!destroyed && !node.isReady()) {
            node.loadFromNBT(tag);
        }
    }

    @Override
    public void setOwner(ServerPlayer p) {
        node.setOwningPlayer(p);
    }

    @Override
    public <T> LazyOptional<T> capability(Capability<T> cap, @Nullable Direction side) {
        return cap == Capabilities.IN_WORLD_GRID_NODE_HOST ? host.cast() : LazyOptional.empty();
    }

    @Override
    public StockSource stock() {
        return stock;
    }

    @Nullable
    @Override
    public IGridNode getGridNode(Direction dir) {
        return node.getNode();
    }

    @Override
    public void onSaveChanges(Ae2GridLink owner, IGridNode gridNode) {
        be.setChanged();
    }

    @Override
    public void onStateChanged(Ae2GridLink owner, IGridNode gridNode, State state) {
        be.requestRefresh();
    }

    @Override
    public void onGridChanged(Ae2GridLink owner, IGridNode gridNode) {
        checkedGrid = null;
        be.requestRefresh();
    }
}
