package fr.eriniumgroup.skyzer.messenger.upgrade;

import fr.eriniumgroup.skyzer.messenger.TerminalCaps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Registre des objets d'amélioration : point d'extension pour les paliers ajoutés par d'autres systèmes. */
public final class MessengerUpgrades {

    private record Pending(Supplier<? extends Item> item, UpgradeEffect effect) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<Item, UpgradeEffect> EFFECTS = new IdentityHashMap<>();

    private MessengerUpgrades() {}

    /** Appelable dès le constructeur du mod : l'objet est résolu à la première lecture. */
    public static synchronized void register(Supplier<? extends Item> item, UpgradeEffect effect) {
        PENDING.add(new Pending(item, effect));
    }

    private static synchronized Map<Item, UpgradeEffect> effects() {
        for (Pending p : PENDING) {
            if (EFFECTS.putIfAbsent(p.item().get(), p.effect()) != null) {
                throw new IllegalStateException("amélioration enregistrée deux fois : " + p.item().get());
            }
        }
        PENDING.clear();
        return EFFECTS;
    }

    public static Optional<UpgradeEffect> effectOf(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : Optional.ofNullable(effects().get(stack.getItem()));
    }

    /** Capacités d'un terminal d'après le contenu de ses cases d'amélioration. */
    public static TerminalCaps capsFor(IItemHandler upgrades) {
        List<Map.Entry<UpgradeEffect, Integer>> list = new ArrayList<>();
        for (int i = 0; i < upgrades.getSlots(); i++) {
            ItemStack st = upgrades.getStackInSlot(i);
            effectOf(st).ifPresent(fx -> list.add(Map.entry(fx, st.getCount())));
        }
        return UpgradeMath.caps(list, UpgradeSettings.fromConfig());
    }
}
