package fr.eriniumgroup.skyzer.screens.inventory;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.essentials.kit.KitScreens;
import fr.eriniumgroup.skyzer.exchange.trade.TradeService;
import fr.eriniumgroup.skyzer.screens.pause.PauseStatus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Ce que les boutons de l'inventaire disent du joueur : une ligne par onglet du livre, son solde, son blason. */
public final class InventoryStatusNet {

    private static final int MIN_TICKS = 10;

    public record Line(Component text, boolean due) {}

    public record Status(String balance, Map<String, Line> lines, @Nullable Crest crest) {}

    public record Request() {}

    private static final Map<UUID, Integer> LAST = new ConcurrentHashMap<>();
    private static PacketRegistrar packets;
    private static volatile Consumer<Status> clientSink = s -> {};

    private InventoryStatusNet() {}

    public static void init() {
        packets = new PacketRegistrar(SkyzerNetwork.channel("inventory", "1"));
        packets.toServer(Request.class, (m, b) -> {}, b -> new Request(), (m, p) -> handle(p));
        packets.toClient(Status.class, InventoryStatusNet::encode, InventoryStatusNet::decode, m -> clientSink.accept(m));
    }

    public static void setClientSink(Consumer<Status> sink) {
        clientSink = sink;
    }

    public static void requestFromClient() {
        packets.sendToServer(new Request());
    }

    private static void handle(ServerPlayer p) {
        int now = p.server.getTickCount();
        Integer last = LAST.get(p.getUUID());
        if (last != null && now >= last && now - last < MIN_TICKS) {
            return;
        }
        LAST.put(p.getUUID(), now);
        packets.send(p, of(p));
    }

    public static Status of(ServerPlayer p) {
        Map<String, Line> lines = new LinkedHashMap<>();
        PauseStatus.lines(p).forEach((id, l) -> lines.put(id, new Line(l.text(), l.due())));
        long kits = KitScreens.ready(p), trades = TradeService.get(p.server).waiting(p.getUUID()).size();
        lines.put("kits", kits > 0 ? new Line(Texts.tr("essentials.kits.ready_n", kits), true) : new Line(Texts.tr("essentials.kits.ready_0"), false));
        if (trades > 0) {
            lines.put("trades", new Line(Texts.tr("exchange.trades.waiting", trades), true));
        }
        return new Status(Money.format(EconomyService.get(p.server).balance(p.getUUID()), Money.locale(p)), lines,
                CrewService.get(p.server).of(p.getUUID()).map(c -> c.crest()).orElse(null));
    }

    public static void forget(UUID player) {
        LAST.remove(player);
    }

    static void encode(Status s, FriendlyByteBuf b) {
        b.writeUtf(s.balance(), 64);
        b.writeMap(s.lines(), (o, k) -> o.writeUtf(k, 64), (o, l) -> {
            o.writeComponent(l.text());
            o.writeBoolean(l.due());
        });
        b.writeNullable(s.crest(), (o, c) -> o.writeNbt(c.save()));
    }

    static Status decode(FriendlyByteBuf b) {
        return new Status(b.readUtf(64), b.readMap(i -> i.readUtf(64), i -> new Line(i.readComponent(), i.readBoolean())),
                b.readNullable(i -> Crest.load(i.readNbt())));
    }
}
