package fr.eriniumgroup.skyzer.contracts.tracking;

import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.contracts.reputation.ReputationUnlocks;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.List;

/**
 * Ce qui fait avancer les Contrats. Un objet jeté par un joueur ou tombé à sa mort est marqué : le ramasser ne
 * compte jamais comme une récolte.
 */
public final class ContractEvents {

    static final String NO_HARVEST = "skyzer_beyond:no_harvest";

    private ContractEvents() {}

    public static void toss(ItemTossEvent event) {
        event.getEntity().getPersistentData().putBoolean(NO_HARVEST, true);
    }

    public static void drops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) {
            event.getDrops().forEach(item -> item.getPersistentData().putBoolean(NO_HARVEST, true));
        }
    }

    public static void pickup(PlayerEvent.ItemPickupEvent event) {
        ItemEntity from = event.getOriginalEntity();
        if (from.getPersistentData().getBoolean(NO_HARVEST) || from.getOwner() instanceof Player) {
            return;
        }
        harvest(event.getEntity(), event.getStack());
    }

    public static void crafted(PlayerEvent.ItemCraftedEvent event) {
        harvest(event.getEntity(), event.getCrafting());
    }

    public static void smelted(PlayerEvent.ItemSmeltedEvent event) {
        harvest(event.getEntity(), event.getSmelting());
    }

    private static void harvest(Player player, ItemStack stack) {
        if (stack.isEmpty() || !(player instanceof ServerPlayer p) || !Guard.realPlayer(p)
                || !ContractsConfig.enabled()) {
            return;
        }
        ContractService.get(p.server).addProgress(p, ContractType.HARVEST, TargetKind.ITEM,
                BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount());
    }

    public static void death(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getSource().getEntity() instanceof ServerPlayer p)
                || p == event.getEntity() || !Guard.realPlayer(p) || !ContractsConfig.enabled()) {
            return;
        }
        ContractService.get(p.server).addProgress(p, ContractType.HUNT, TargetKind.ENTITY,
                BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()).toString(), 1);
    }

    /** Entrée réelle dans le monde (après le Sceau) : tirage, paliers, titre, rappel. */
    public static void joined(ServerPlayer p) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        ReputationUnlocks.catchUp(p);
        p.refreshDisplayName();
        p.refreshTabListName();
        if (!ContractsConfig.enabled()) {
            return;
        }
        List<Contract> contracts = ContractService.get(p.server).contractsOf(p);
        long active = contracts.stream().filter(c -> !c.completed).count();
        if (active > 0) {
            p.sendSystemMessage(Texts.tr("contracts.reminder", active));
        }
    }
}
