package fr.eriniumgroup.skyzer.client.codex;

import fr.eriniumgroup.skyzer.client.toast.SkyzerToast;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.codex.CodexIndex;
import fr.eriniumgroup.skyzer.codex.CodexNetwork;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.world.item.ItemStack;

/** Réception du canal « codex ». */
public final class CodexClientPackets {

    private CodexClientPackets() {}

    public static void catalog(CodexNetwork.CatalogPacket m) {
        CodexIndex.receive(m.entries());
    }

    public static void toast(CodexNetwork.ToastPacket m) {
        SkyzerToast.show(SkyzerToast.Kind.CODEX, Texts.tr("codex.toast.read"), m.subtitle(), m.icon());
    }

    public static void daily(CodexNetwork.DailyStatusPacket m) {
        DailyClientState.update(m.claimable(), m.millisToReset());
        if (m.toast()) {
            SkyzerToast.show(SkyzerToast.Kind.DAILY, Texts.tr("daily.toast"), Texts.tr("daily.reminder"),
                    new ItemStack(CodexContent.AUTEL_ITEM.get()));
        }
    }
}
