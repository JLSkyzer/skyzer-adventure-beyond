package fr.eriniumgroup.skyzer.warehouse.craft;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** À quoi sert chaque case d'une machine, trouvé en essayant sans rien déplacer (S8.2). */
public final class SlotProbe {

    public enum Role {
        INPUT, OUTPUT, FUEL,
        /** N'accepte que certains objets : moule, amélioration, ou l'ingrédient d'une seule recette. */
        RESERVED,
        UNKNOWN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** @param face {@code null} : l'inventaire vu sans face */
    public record Slot(@Nullable Direction face, int index, Role role) {
        /** Nom gardé avec les corrections du joueur. */
        public String key() {
            return (face == null ? "any" : face.getName()) + ":" + index;
        }
    }

    /** Un inventaire géant (coffre d'un mod de stockage) n'est pas lu en entier. */
    static final int MAX_SLOTS = 64;

    private SlotProbe() {}

    @Nullable
    static IItemHandler handler(BlockEntity machine, @Nullable Direction face) {
        return machine.getCapability(ForgeCapabilities.ITEM_HANDLER, face).resolve().orElse(null);
    }

    /** Faces à essayer : les six, puis sans face pour les machines qui ne répondent que là. */
    static List<Direction> faces() {
        List<Direction> l = new ArrayList<>(List.of(Direction.values()));
        l.add(null);
        return l;
    }

    /** @param samples objets à présenter en plus des ordinaires : les ingrédients et résultats des cartes */
    public static List<Slot> probe(BlockEntity machine, List<ItemStack> samples) {
        List<ItemStack> plain = new ArrayList<>(List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COBBLESTONE),
                new ItemStack(Items.WHEAT), new ItemStack(Items.REDSTONE), new ItemStack(Items.DIAMOND), new ItemStack(Items.BEEF)));
        List<ItemStack> burning = new ArrayList<>(List.of(new ItemStack(Items.COAL), new ItemStack(Items.CHARCOAL)));
        samples.stream().filter(s -> !s.isEmpty()).forEach(s -> (ForgeHooks.getBurnTime(s, null) > 0 ? burning : plain).add(s.copyWithCount(1)));
        List<Slot> out = new ArrayList<>();
        for (Direction f : faces()) {
            IItemHandler h = handler(machine, f);
            for (int i = 0; h != null && i < Math.min(MAX_SLOTS, h.getSlots()); i++) {
                out.add(new Slot(f, i, role(h, i, plain, burning)));
            }
        }
        return out;
    }

    private static Role role(IItemHandler h, int slot, List<ItemStack> plain, List<ItemStack> burning) {
        long cold = plain.stream().filter(s -> accepts(h, slot, s)).count(), hot = burning.stream().filter(s -> accepts(h, slot, s)).count();
        if (cold == 0 && hot == 0) {
            // rien n'y entre : une sortie, ou une case réservée à un objet que nous n'avons pas essayé et qui ne se vide pas
            return h.getStackInSlot(slot).isEmpty() || !h.extractItem(slot, 1, true).isEmpty() ? Role.OUTPUT : Role.UNKNOWN;
        }
        return cold == 0 ? Role.FUEL : cold <= 2 && hot == 0 ? Role.RESERVED : Role.INPUT;
    }

    /** Une case occupée refuse tout autre objet : sa règle se lit alors dans {@code isItemValid}. */
    static boolean accepts(IItemHandler h, int slot, ItemStack one) {
        return h.isItemValid(slot, one) && (!h.getStackInSlot(slot).isEmpty() || h.insertItem(slot, one, true).isEmpty());
    }
}
