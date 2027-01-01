package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.objective.AdvancementObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.BreakObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.CraftObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.KillObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.objective.PlaceObjective;
import fr.eriniumgroup.skyzer.core.tracking.SmeltedCount;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Optional;

/** Événements du jeu qui font avancer les objectifs. Les faux joueurs sont écartés par le service (§16). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class ObjectiveEvents {

    private ObjectiveEvents() {}

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            crafted(p, e.getCrafting(), e.getCrafting().getCount(), false);
        }
    }

    @SubscribeEvent
    public static void onSmelted(PlayerEvent.ItemSmeltedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            crafted(p, e.getSmelting(), SmeltedCount.of(e.getSmelting()), true);
        }
    }

    private static void crafted(ServerPlayer p, ItemStack stack, int count, boolean smelted) {
        if (!ChroniclesConfig.enabled() || stack.isEmpty() || count <= 0) {
            return;
        }
        ChroniclesService.get(p.server).addProgress(p, ObjectiveType.CRAFT, ForgeRegistries.ITEMS.getKey(stack.getItem()), o -> {
            CraftObjective c = (CraftObjective) o;
            return (!smelted || c.includeSmelting()) && ItemMatch.matches(c.item(), c.tag(), stack);
        }, count);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!ChroniclesConfig.enabled() || !(e.getSource().getEntity() instanceof ServerPlayer p) || p == e.getEntity()) {
            return;
        }
        var type = e.getEntity().getType();
        ChroniclesService.get(p.server).addProgress(p, ObjectiveType.KILL, ForgeRegistries.ENTITY_TYPES.getKey(type), o -> {
            KillObjective k = (KillObjective) o;
            return k.entity().map(id -> id.equals(ForgeRegistries.ENTITY_TYPES.getKey(type))).orElse(false)
                    || k.entityTag().map(tag -> type.is(TagKey.create(Registries.ENTITY_TYPE, tag))).orElse(false);
        }, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (ChroniclesConfig.enabled() && e.getEntity() instanceof ServerPlayer p) {
            BlockState state = e.getPlacedBlock();
            ChroniclesService.get(p.server).addProgress(p, ObjectiveType.PLACE, ForgeRegistries.BLOCKS.getKey(state.getBlock()), o -> {
                PlaceObjective b = (PlaceObjective) o;
                return block(state, b.block(), b.blockTag());
            }, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (ChroniclesConfig.enabled() && e.getPlayer() instanceof ServerPlayer p) {
            BlockState state = e.getState();
            ChroniclesService.get(p.server).addProgress(p, ObjectiveType.BREAK, ForgeRegistries.BLOCKS.getKey(state.getBlock()), o -> {
                BreakObjective b = (BreakObjective) o;
                return block(state, b.block(), b.blockTag());
            }, 1);
        }
    }

    private static boolean block(BlockState state, Optional<ResourceLocation> id, Optional<ResourceLocation> tag) {
        return id.map(i -> i.equals(ForgeRegistries.BLOCKS.getKey(state.getBlock()))).orElse(false)
                || tag.map(t -> state.is(TagKey.create(Registries.BLOCK, t))).orElse(false);
    }

    @SubscribeEvent
    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent e) {
        if (ChroniclesConfig.enabled() && e.getEntity() instanceof ServerPlayer p) {
            ResourceLocation id = e.getAdvancement().getId();
            ChroniclesService.get(p.server).addProgress(p, ObjectiveType.ADVANCEMENT, id,
                    o -> ((AdvancementObjective) o).advancement().equals(id), 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLevelChange(PlayerXpEvent.LevelChange e) {
        if (ChroniclesConfig.enabled() && e.getEntity() instanceof ServerPlayer p && e.getLevels() > 0) {
            // l'événement précède l'écriture du niveau : on relit après, au tick courant
            p.server.tell(new net.minecraft.server.TickTask(p.server.getTickCount(), () -> {
                var team = ChroniclesService.get(p.server).teamOf(p.getUUID());
                // toute l'équipe : un seul membre ferait passer pour perdu ce que les autres tiennent
                var members = java.util.List.copyOf(
                        fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers.active().onlineMembers(p.server, team));
                PossessionTicker.evaluate(p.server, team, members.isEmpty() ? java.util.List.of(p) : members);
            }));
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            VisitTicker.check(p);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !ChroniclesConfig.enabled()) {
            return;
        }
        int tick = e.getServer().getTickCount();
        if (tick % ChroniclesConfig.VISIT_CHECK_INTERVAL_TICKS.get() == 0) {
            VisitTicker.tick(e.getServer());
        }
        if (tick % ChroniclesConfig.POSSESSION_CHECK_INTERVAL_TICKS.get() == 0) {
            PossessionTicker.tick(e.getServer());
        }
        if (tick % 20 == 0) {
            ChroniclesService.get(e.getServer()).tick();
        }
    }
}
