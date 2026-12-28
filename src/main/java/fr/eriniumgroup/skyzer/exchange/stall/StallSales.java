package fr.eriniumgroup.skyzer.exchange.stall;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Ventes et rachats faits pendant l'absence du propriétaire : résumés à la connexion, un avis au Relais par vente. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class StallSales extends SavedData {

    private static final class Summary {
        long sold, earned, bought, spent;
    }

    private final Map<UUID, Summary> pending = new HashMap<>();

    public static StallSales get(MinecraftServer server) {
        return SkyzerData.getDoubled(server, "skyzer_beyond_exchange_stall_sales", StallSales::load, StallSales::new, StallSales::new);
    }

    /** @param items nombre d'objets vendus par l'Étal, négatif pour un rachat. */
    static void record(ServerPlayer visitor, StallBlockEntity be, StallOffer offer, long items, long cents) {
        MinecraftServer server = visitor.server;
        UUID owner = be.owner();
        boolean sale = items > 0;
        long count = Math.abs(items);
        ServerPlayer online = server.getPlayerList().getPlayer(owner);
        BlockPos at = be.getBlockPos();
        Component stall = Component.literal(be.name().isEmpty() ? be.ownerName() : be.name());
        Component text = Texts.tr(sale ? "exchange.stall.notice_sold" : "exchange.stall.notice_bought",
                visitor.getGameProfile().getName(), count, offer.template().getHoverName(),
                Money.format(cents, online == null ? Locale.FRENCH : Money.locale(online)), stall,
                at.getX(), at.getY(), at.getZ());
        if (online != null) {
            online.sendSystemMessage(text);
            return;
        }
        StallSales data = get(server);
        Summary s = data.pending.computeIfAbsent(owner, k -> new Summary());
        long lots = count / offer.lotSize();
        if (sale) {
            s.sold += lots;
            s.earned += cents;
        } else {
            s.bought += lots;
            s.spent += cents;
        }
        data.setDirty();
        // Boîte pleine : l'avis n'apporte rien de plus que le résumé, on ne l'empile pas sans fin.
        if (MailService.get(server).canAcceptMessage(owner)) {
            ExchangeDelivery.toMail(server, owner, List.of(), MailKind.SALE_NOTICE, text, "", 0);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        StallSales data = get(p.server);
        Summary s = data.pending.remove(p.getUUID());
        if (s == null) {
            return;
        }
        data.setDirty();
        if (s.sold > 0 || s.earned > 0) {
            p.sendSystemMessage(Texts.tr("exchange.stall.summary_sold", s.sold, Money.format(s.earned, Money.locale(p))));
        }
        if (s.bought > 0 || s.spent > 0) {
            p.sendSystemMessage(Texts.tr("exchange.stall.summary_bought", s.bought, Money.format(s.spent, Money.locale(p))));
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        pending.forEach((owner, s) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Owner", owner);
            c.putLong("Sold", s.sold);
            c.putLong("Earned", s.earned);
            c.putLong("Bought", s.bought);
            c.putLong("Spent", s.spent);
            list.add(c);
        });
        tag.put("Pending", list);
        return tag;
    }

    public static StallSales load(CompoundTag tag) {
        StallSales data = new StallSales();
        for (Tag t : tag.getList("Pending", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Summary s = new Summary();
            s.sold = c.getLong("Sold");
            s.earned = c.getLong("Earned");
            s.bought = c.getLong("Bought");
            s.spent = c.getLong("Spent");
            data.pending.put(c.getUUID("Owner"), s);
        }
        return data;
    }
}
