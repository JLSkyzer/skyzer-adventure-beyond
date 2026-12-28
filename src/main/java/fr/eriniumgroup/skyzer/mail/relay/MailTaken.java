package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/**
 * Prises de courrier et arrêts brutaux. L'inventaire et les courriers ne sont pas écrits au même instant : chaque prise
 * est notée des deux côtés, et la connexion règle ce qu'un seul des deux fichiers connaît.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class MailTaken {

    private static final String KEY = "skyzer_mail_taken";

    private MailTaken() {}

    /** Sort une pile d'un courrier ; l'appelant la donne au joueur dans le même appel. */
    public static ItemStack take(ServerPlayer p, UUID mailId, int index, int max) {
        MailService mail = MailService.get(p.server);
        ItemStack out = mail.takeItem(p.getUUID(), mailId, index, max);
        if (!out.isEmpty()) {
            CompoundTag mine = mark(p);
            long seq = mail.noteTaken(p.getUUID(), mailId, out);
            ListTag kept = new ListTag();
            long safe = mail.seqOnDisk(p.getUUID());
            for (Tag t : mine.getList("Taken", Tag.TAG_COMPOUND)) {
                if (((CompoundTag) t).getLong("Seq") > safe) {
                    kept.add(t);
                }
            }
            kept.add(MailService.saveTaken(new MailService.Taken(seq, mailId, out)));
            mine.put("Taken", kept);
            mine.putLong("Seq", seq);
            write(p, mine);
        }
        return out;
    }

    private static CompoundTag mark(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
    }

    private static void write(ServerPlayer p, CompoundTag mine) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.put(KEY, mine);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    public static void reconcile(ServerPlayer p) {
        MailService mail = MailService.get(p.server);
        UUID id = p.getUUID();
        CompoundTag mine = mark(p);
        long seq = mine.getLong("Seq"), boxSeq = mail.seq(id);
        // l'inventaire a la pile, le courrier aussi
        for (MailService.Taken t : MailService.loadTaken(mine.getList("Taken", Tag.TAG_COMPOUND))) {
            if (t.seq() > boxSeq) {
                mail.removeLike(id, t.mail(), t.stack());
            }
        }
        // le courrier ne l'a plus, l'inventaire non plus
        List<ItemStack> lost = mail.settle(id, seq).stream().map(MailService.Taken::stack).toList();
        if (!lost.isEmpty()) {
            mail.deliver(id, Mail.create(MailKind.DELIVERY, "", Texts.tr("mail.overflow"), "", lost, 0));
        }
        mail.raiseSeq(id, seq);
        if (boxSeq > seq) {
            mine.putLong("Seq", boxSeq);
            write(p, mine);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            reconcile(p);
        }
    }

    /** Appelé une fois le fichier du joueur écrit. */
    @SubscribeEvent
    public static void onSaved(PlayerEvent.SaveToFile e) {
        if (e.getEntity() instanceof ServerPlayer p && p.server.isSameThread()) {
            MailService.get(p.server).confirm(p.getUUID(), mark(p).getLong("Seq"));
        }
    }
}
