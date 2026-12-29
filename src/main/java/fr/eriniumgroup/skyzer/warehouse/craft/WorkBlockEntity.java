package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.net.WetBin;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Poste de travail : un robot y apporte des ingrédients, il les transforme, un robot remporte le résultat. Il ne sert qu'une
 * commande à la fois. Tout ce qu'il tient est dans son chunk, transformation comprise.
 */
public abstract class WorkBlockEntity extends WarehouseBlockEntity {

    /**
     * Le lot confié à ce poste.
     *
     * @param runs tours qui n'ont pas encore donné leur résultat
     */
    public record Ticket(UUID order, Card<ItemKey> card, long runs) {
        Ticket withRuns(long n) {
            return new Ticket(order, card, n);
        }
    }

    /** Un résultat attend au plus ce temps, en ticks, qu'une pile se forme. */
    private static final int PATIENCE = 400, BATCH = 16;

    protected final class Bin extends WetBin {
        Bin(int slots) {
            super(slots);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    }

    protected final Bin input, output;
    @Nullable private Ticket ticket;
    private Cause cause = Cause.NONE;
    private long readySince = -1;

    protected WorkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int in, int out) {
        super(type, pos, state);
        input = new Bin(in);
        output = new Bin(out);
    }

    // --- commandes ---

    /** Ce poste sait-il faire cette carte ? */
    public abstract boolean suits(Card<ItemKey> card);

    /** Un passage de travail, toutes les quelques ticks. */
    public abstract void work(WarehouseNet net, long now);

    /** Durée d'un tour en ticks ; 0 si on ne la connaît pas encore. */
    public abstract double pace();

    /** Quelque chose est-il engagé et ne peut plus être rendu (dans une machine) ? */
    protected abstract boolean committed();

    @Nullable
    public final Ticket ticket() {
        return ticket;
    }

    public final Cause cause() {
        return cause;
    }

    protected final void because(Cause c) {
        cause = c;
    }

    /** Libre : ni lot, ni reste à ramasser. */
    public final boolean free() {
        return ticket == null && Bins.content(input).isEmpty() && Bins.content(output).isEmpty() && debts().isEmpty();
    }

    /** Tours de cette carte que le poste peut recevoir d'un coup, résultats compris. */
    public final long holds(Card<ItemKey> card) {
        return Math.min(Lots.holds((long n) -> card.needs(n), WetBin::stackOf, input.getSlots()), Lots.holds(card.gives(), WetBin::stackOf, output.getSlots()));
    }

    public final void assign(UUID order, Card<ItemKey> card, long runs) {
        setTicket(new Ticket(order, card, runs));
        cause = Cause.NONE;
    }

    protected void setTicket(@Nullable Ticket t) {
        ticket = t;
        setChanged();
        sync();
    }

    /** Résultats que ce poste doit encore donner à cette commande, faits ou à faire. */
    public final long held(Order o) {
        return ticket == null || !ticket.order().equals(o.id) ? 0 : o.card.expected(ticket.runs()) + ready(o);
    }

    /** Résultats de cette commande déjà dans le bac de sortie. */
    public final long ready(Order o) {
        return ticket == null || !ticket.order().equals(o.id) ? 0 : Bins.count(output, o.card.result().key());
    }

    /** Il ne viendra plus rien de plus : ne garder que les tours possibles avec ce qui est là et ce qui arrive. */
    public void trim(Map<ItemKey, Long> coming) {
        if (ticket != null && !committed()) {
            Map<ItemKey, Long> have = Bins.content(input);
            coming.forEach((k, n) -> have.merge(k, n, Long::sum));
            long can = Lots.possible(have, ticket.card());
            if (can < ticket.runs()) {
                setTicket(ticket.withRuns(can));
            }
        }
        closeIfDone();
    }

    /** La commande est annulée ou n'existe plus : rendre tout ce qui n'est pas transformé. */
    public void release() {
        if (ticket != null && !committed() && debts().isEmpty()) {
            setTicket(ticket.withRuns(0));
            closeIfDone();
        }
    }

    private void closeIfDone() {
        if (ticket != null && ticket.runs() <= 0 && Bins.count(output, ticket.card().result().key()) == 0) {
            setTicket(null);
        }
    }

    /** Un robot vient de prendre ces objets : combien étaient des résultats de la commande. */
    public final long taken(ItemKey key, long n) {
        return ticket != null && ticket.card().result().key().equals(key) ? n : 0;
    }

    /** Objets de cette sorte dans ce poste, ingrédients et résultats. */
    public final long inside(ItemKey key) {
        return Bins.count(input, key) + Bins.count(output, key);
    }

    @Nullable
    public final UUID order() {
        return ticket == null ? null : ticket.order();
    }

    /** Tours finis : le résultat est dans le bac de sortie. */
    protected final void finished(long runs) {
        setTicket(ticket.withRuns(Math.max(0, ticket.runs() - runs)));
        repay();
    }

    /** Un résultat refait après une coupure efface celui qu'un robot avait déjà emporté. */
    protected final void repay() {
        debts().forEach((k, n) -> settle(k, Bins.take(output, k, n)));
    }

    // --- ce qu'un robot prend et pose ---

    /** Ingrédients de trop : un lot raccourci, une carte abandonnée. */
    protected Map<ItemKey, Long> surplus() {
        Map<ItemKey, Long> m = Bins.content(input);
        if (ticket != null) {
            ticket.card().needs(ticket.runs()).forEach((k, n) -> m.computeIfPresent(k, (x, had) -> had - n));
        }
        m.values().removeIf(n -> n <= 0);
        return m;
    }

    @Override
    public final Map<ItemKey, Long> deposited() {
        Map<ItemKey, Long> m = new LinkedHashMap<>(Bins.content(output));
        surplus().forEach((k, n) -> m.merge(k, n, Long::sum));
        if (m.isEmpty()) {
            readySince = -1;
        }
        return m;
    }

    /** @param free ce qui attend ici et qu'aucun robot ne vient déjà chercher */
    public final boolean settled(long now, Map<ItemKey, Long> free) {
        if (readySince < 0) {
            readySince = now;
        }
        // une machine lente ne fait pas venir un robot pour chaque objet : un lot, la fin du travail, ou une longue attente
        return !more() || now - readySince >= PATIENCE || free.entrySet().stream().mapToLong(e -> DropItem.weigh(e.getKey(), Math.min(e.getValue(), Bins.count(output, e.getKey())))).sum() >= BATCH;
    }

    /** D'autres résultats vont-ils encore sortir ici ? */
    protected boolean more() {
        return ticket != null && ticket.runs() > 0;
    }

    /** Un robot vient chercher : ce qui sort ensuite attend de nouveau un lot. */
    public final void claimed(long now) {
        readySince = now;
    }

    @Override
    public final long takeable(ItemKey key) {
        return deposited().getOrDefault(key, 0L);
    }

    @Override
    public final long room(ItemKey key, long wanted) {
        return Bins.room(input, key, wanted, Map.of());
    }

    @Override
    public final long move(ItemKey key, long delta) {
        if (delta > 0) {
            return Bins.put(input, key, delta);
        }
        long left = -delta - Bins.take(output, key, -delta);
        left -= Bins.take(input, key, left);
        closeIfDone();
        return left;
    }

    @Override
    public final long undo(ItemKey key, long delta) {
        return delta > 0 ? delta - Bins.take(input, key, delta) : Bins.put(output, key, -delta);
    }

    public void dropAll(Consumer<ItemStack> to) {
        for (Bin b : java.util.List.of(input, output)) {
            for (int i = 0; i < b.getSlots(); i++) {
                if (!b.getStackInSlot(i).isEmpty()) {
                    to.accept(b.getStackInSlot(i));
                    b.setStackInSlot(i, ItemStack.EMPTY);
                }
            }
        }
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("In", input.serializeNBT());
        tag.put("Out", output.serializeNBT());
        saveTicket(tag);
    }

    private void saveTicket(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        if (ticket != null) {
            t.putUUID("Order", ticket.order());
            t.put("Card", Cards.save(ticket.card()));
            t.putLong("Runs", ticket.runs());
        }
        tag.put("Ticket", t);
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (tag.contains("In")) {
            input.deserializeNBT(tag.getCompound("In"));
            output.deserializeNBT(tag.getCompound("Out"));
        }
        if (tag.contains("Ticket")) {
            CompoundTag t = tag.getCompound("Ticket");
            Card<ItemKey> c = t.isEmpty() ? null : Cards.load(t.getCompound("Card"));
            ticket = c == null ? null : new Ticket(t.getUUID("Order"), c, t.getLong("Runs"));
        }
    }

    /** Le client ne voit que la carte en cours, pour l'animation. */
    @Override
    protected void saveClient(CompoundTag tag) {
        saveTicket(tag);
    }
}
