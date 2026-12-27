package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNode;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Station d'automatisation (S8.3) : des cartes vierges, et les cartes écrites que tout l'Entrepôt peut lancer. */
public final class AutomationBlockEntity extends WarehouseNode {

    public static final int MAX_CARDS = 36, MAX_BLANK = 64;

    /** @param flagged elle n'a rien donné la dernière fois : à vérifier */
    public record Written(UUID id, Card<ItemKey> card, boolean flagged) {}

    private final List<Written> cards = new ArrayList<>();
    private int blank;

    public AutomationBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.AUTOMATION_BE.get(), pos, state);
    }

    public List<Written> cards() {
        return List.copyOf(cards);
    }

    @Nullable
    public Written card(UUID id) {
        return cards.stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
    }

    public int blank() {
        return blank;
    }

    /** Range ces cartes, vierges ou écrites ; rend combien y sont entrées. */
    public int insert(ItemStack s) {
        Card<ItemKey> c = RecipeCardItem.read(s);
        int n = c == null ? Math.min(s.getCount(), MAX_BLANK - blank) : cards.size() < MAX_CARDS ? 1 : 0;
        if (n <= 0) {
            return 0;
        }
        if (c == null) {
            blank += n;
        } else {
            cards.add(new Written(UUID.randomUUID(), c, false));
        }
        changed();
        return n;
    }

    /** Écrit une carte vierge ; faux s'il n'y en a plus ou s'il n'y a plus de place. */
    public boolean write(Card<ItemKey> c) {
        if (blank <= 0 || cards.size() >= MAX_CARDS || !c.valid(Cards.MAX_COUNT)) {
            return false;
        }
        blank--;
        cards.add(new Written(UUID.randomUUID(), c, false));
        changed();
        return true;
    }

    /** Efface une carte : elle redevient vierge. */
    public boolean erase(UUID id) {
        if (blank >= MAX_BLANK || !cards.removeIf(c -> c.id().equals(id))) {
            return false;
        }
        blank++;
        changed();
        return true;
    }

    /** Sort une carte écrite ; vide si elle n'y est plus. */
    public ItemStack take(UUID id) {
        Written w = card(id);
        if (w == null) {
            return ItemStack.EMPTY;
        }
        cards.remove(w);
        changed();
        return RecipeCardItem.written(w.card());
    }

    public ItemStack takeBlank() {
        ItemStack s = new ItemStack(WarehouseContent.RECIPE_CARD.get(), blank);
        blank = 0;
        changed();
        return s;
    }

    /** Dit d'une carte qu'elle marche, ou qu'elle est à vérifier. */
    public void flag(Card<ItemKey> card, boolean bad) {
        for (int i = 0; i < cards.size(); i++) {
            Written w = cards.get(i);
            if (w.flagged() != bad && w.card().equals(card)) {
                cards.set(i, new Written(w.id(), w.card(), bad));
                changed();
            }
        }
    }

    private void changed() {
        setChanged();
    }

    public void dropAll(Consumer<ItemStack> to) {
        if (blank > 0) {
            to.accept(takeBlank());
        }
        for (Written w : cards()) {
            to.accept(take(w.id()));
        }
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        ListTag l = new ListTag();
        for (Written w : cards) {
            CompoundTag t = Cards.save(w.card());
            t.putUUID("Id", w.id());
            t.putBoolean("Flagged", w.flagged());
            l.add(t);
        }
        tag.put("Cards", l);
        tag.putInt("Blank", blank);
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (!tag.contains("Cards")) {
            return;
        }
        cards.clear();
        for (Tag t : tag.getList("Cards", Tag.TAG_COMPOUND)) {
            Card<ItemKey> c = Cards.load((CompoundTag) t);
            if (c != null) {
                cards.add(new Written(((CompoundTag) t).getUUID("Id"), c, ((CompoundTag) t).getBoolean("Flagged")));
            }
        }
        blank = tag.getInt("Blank");
    }
}
