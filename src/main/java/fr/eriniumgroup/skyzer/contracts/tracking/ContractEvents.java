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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.List;

/**
 * Ce qui fait avancer les Contrats. La récolte n'est comptée qu'à la création de l'objet (butin d'un mob tué, pêche,
 * atelier, four) : ramasser ne compte jamais, un objet reposé, jeté ou sorti d'un conteneur ne vaut donc rien.
 */
public final class ContractEvents {

    private ContractEvents() {}

    /** Butins d'un mob tué par le joueur lui-même. */
    public static void drops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        // joueur, monture à coffre, mob qui a ramassé ou reçu un objet : leurs butins peuvent venir d'un joueur
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || victim instanceof Player
                || victim instanceof AbstractHorse || victim instanceof Mob mob && mob.isPersistenceRequired()) {
            return;
        }
        event.getDrops().forEach(item -> harvest(p, item.getItem()));
    }

    public static void fished(ItemFishedEvent event) {
        event.getDrops().forEach(stack -> harvest(event.getEntity(), stack));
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
