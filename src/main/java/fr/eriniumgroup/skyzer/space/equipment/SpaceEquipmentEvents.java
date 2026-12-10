package fr.eriniumgroup.skyzer.space.equipment;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Attache, conservation et règle de mort de l'Équipement spatial. Actif même espace coupé : rien ne doit se perdre. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SpaceEquipmentEvents {

    private SpaceEquipmentEvents() {}

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> e) {
        if (e.getObject() instanceof Player) {
            e.addCapability(SkyzerBeyond.id("space_equipment"), new SpaceEquipment.Provider());
        }
    }

    /**
     * Retour de l'End comme réapparition : on recopie toujours ce qui reste. À la mort sans keepInventory, les cases
     * ont déjà été vidées dans les objets lâchés, il ne reste donc rien à dupliquer.
     */
    @SubscribeEvent
    public static void clone(PlayerEvent.Clone e) {
        Player old = e.getOriginal();
        old.reviveCaps(); // les capacités de l'ancien joueur sont déjà invalidées : sans cela tout serait perdu
        SpaceEquipment.of(old).ifPresent(from -> SpaceEquipment.of(e.getEntity()).ifPresent(to -> {
            to.load(from.save().copy());
            to.parachuteOpen = false;
        }));
        old.invalidateCaps();
    }

    /** Avant Corpse (priorité LOWEST), qui ramasse les objets lâchés. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void drops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)
                || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        SpaceEquipment.of(p).ifPresent(eq -> {
            for (ItemStack stack : eq.takeAll()) {
                ItemEntity item = new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), stack);
                item.setDefaultPickUpDelay();
                e.getDrops().add(item);
            }
        });
    }
}
