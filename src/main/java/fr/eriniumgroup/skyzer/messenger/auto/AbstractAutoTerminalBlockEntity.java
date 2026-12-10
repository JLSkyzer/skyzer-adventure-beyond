package fr.eriniumgroup.skyzer.messenger.auto;

import fr.eriniumgroup.skyzer.messenger.MessengerConfig;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.protection.Ownership;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Socle des terminaux automatiques : propriétaire obligatoire, tampon de 9 cases visible par les câbles de transport,
 * réserve d'énergie, un pas de logique toutes les {@code autoStepTicks} quand le chunk est chargé.
 */
public abstract class AbstractAutoTerminalBlockEntity extends AbstractTerminalBlockEntity {

    public static final int AUTO_BUFFER_SLOTS = 9;

    private final TerminalEnergy energy = new TerminalEnergy(MessengerConfig.autoEnergyCapacity(),
            MessengerConfig.autoEnergyMaxReceive(), this::setChanged);
    private AutoStatus status = AutoStatus.IDLE;
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.empty();
    private LazyOptional<IItemHandler> itemCap = LazyOptional.empty();

    protected AbstractAutoTerminalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, AUTO_BUFFER_SLOTS);
    }

    public TerminalEnergy energy() {
        return energy;
    }

    public AutoStatus status() {
        return status;
    }

    protected void setStatus(AutoStatus s) {
        if (status != s) {
            status = s;
            setChanged();
        }
    }

    @Override
    protected void resetForNewOwner() {
        super.resetForNewOwner();
        status = AutoStatus.IDLE;
    }

    /** Droit de lire et de changer les réglages : propriétaire ou staff. */
    public boolean canManage(ServerPlayer p) {
        return Ownership.canManage(p, this);
    }

    /** Ce que les câbles de transport voient du tampon. */
    protected abstract IItemHandler exposedBuffer();

    /** Un pas de logique, côté serveur. */
    public abstract void step();

    /** Appelé à chaque mise à jour d'un voisin. */
    public void onNeighborSignal(boolean powered) {}

    protected MessengerService service(ServerLevel l) {
        return MessengerService.get(l.getServer());
    }

    /** Un Messager libre qu'aucun voyage en file n'attend déjà. */
    protected boolean messengerFree(MessengerService svc) {
        return svc.freeMessengers(terminalId()) - svc.queueSize(terminalId()) > 0;
    }

    /** L'inventaire du bloc voisin, seulement si son chunk est chargé. */
    protected Optional<IItemHandler> neighbor(Direction face) {
        if (level == null) {
            return Optional.empty();
        }
        BlockPos at = worldPosition.relative(face);
        if (!level.isLoaded(at)) {
            return Optional.empty();
        }
        BlockEntity be = level.getBlockEntity(at);
        return be == null ? Optional.empty()
                : be.getCapability(ForgeCapabilities.ITEM_HANDLER, face.getOpposite()).resolve();
    }

    // --- capacités ---

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (!isRemoved()) {
            if (cap == ForgeCapabilities.ENERGY) {
                if (!energyCap.isPresent()) {
                    energyCap = LazyOptional.of(() -> energy);
                }
                return energyCap.cast();
            }
            if (cap == ForgeCapabilities.ITEM_HANDLER) {
                if (!itemCap.isPresent()) {
                    IItemHandler h = exposedBuffer();
                    itemCap = LazyOptional.of(() -> h);
                }
                return itemCap.cast();
            }
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
        itemCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        energyCap = LazyOptional.empty();
        itemCap = LazyOptional.empty();
    }

    // --- sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putString("Status", status.name());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy.setStored(tag.getInt("Energy"));
        for (AutoStatus s : AutoStatus.values()) {
            if (s.name().equals(tag.getString("Status"))) {
                status = s;
            }
        }
    }
}
