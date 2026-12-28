package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;

import java.util.Locale;

/**
 * Une goutte : un millième de seau, compté comme un objet. Les fluides suivent ainsi les mêmes réservations, soutes et
 * registre que le reste. Elle n'existe que dans une Cuve ou une soute : entre des mains ou au sol, elle s'efface.
 */
public final class DropItem extends Item {

    /** Gouttes d'une « pile » : quatre seaux (S4.4). */
    public static final int PILE = 4 * FluidType.BUCKET_VOLUME;

    public DropItem(Properties p) {
        super(p);
    }

    /** Ce fluide, données comprises ; la quantité n'en fait pas partie. */
    public static ItemKey key(FluidStack fluid) {
        ItemStack s = new ItemStack(WarehouseContent.DROP.get());
        CompoundTag t = fluid.writeToNBT(new CompoundTag());
        t.remove("Amount");
        if (t.getCompound("Tag").isEmpty()) {
            t.remove("Tag"); // des données vides, écrites par une recette, ne font pas un autre fluide
        }
        s.setTag(t);
        return ItemKey.of(s);
    }

    public static boolean is(ItemKey key) {
        return key.item() instanceof DropItem;
    }

    /** Ce que pèse cette quantité face à des objets : une pile de gouttes vaut une pile, sinon un quart de seau passerait pour 250 objets. */
    public static long weigh(ItemKey key, long n) {
        return is(key) ? (n * 64 + PILE - 1) / PILE : n;
    }

    public static FluidStack fluid(ItemStack drop, long mb) {
        if (!(drop.getItem() instanceof DropItem) || drop.getTag() == null) {
            return FluidStack.EMPTY;
        }
        CompoundTag t = drop.getTag().copy();
        t.putInt("Amount", (int) Math.min(Integer.MAX_VALUE, mb));
        return FluidStack.loadFluidStackFromNBT(t);
    }

    public static FluidStack fluid(ItemKey key, long mb) {
        return fluid(key.stack(1), mb);
    }

    /** En seaux, un chiffre après la virgule s'il compte : « 12 », « 12.5 ». */
    public static String buckets(long mb) {
        long tenth = mb / 100;
        return mb > 0 && tenth == 0 ? "< 0.1" : tenth % 10 == 0 || tenth >= 1000 ? String.format(Locale.ROOT, "%,d", tenth / 10) : String.format(Locale.ROOT, "%.1f", tenth / 10.0);
    }

    @Override
    public Component getName(ItemStack stack) {
        FluidStack f = fluid(stack, FluidType.BUCKET_VOLUME);
        return f.isEmpty() ? super.getName(stack) : f.getDisplayName();
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity who, int slot, boolean selected) {
        if (!level.isClientSide) {
            stack.setCount(0);
        }
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        entity.discard();
        return true;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }
}
