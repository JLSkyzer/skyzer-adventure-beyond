package fr.eriniumgroup.skyzer.chronicles.editor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.web.WebProtocol;

/**
 * Majorant estimé de l'état envoyé au livre ou à l'éditeur quand un chapitre est affiché : le texte des définitions,
 * plus une marge pour ce que la page ajoute (icônes, noms traduits, statuts).
 */
public final class StateSize {

    /** Marge sous la limite d'un état, pour les onglets et les champs communs. */
    public static final int LIMIT = WebProtocol.MAX_STATE_CHARS - 12_000;

    private StateSize() {}

    private static <T> int length(Codec<T> codec, T value) {
        return codec.encodeStart(JsonOps.INSTANCE, value).result().orElseThrow().toString().length();
    }

    public static int of(ChronicleDefinitions defs, String chapter) {
        int size = 0;
        for (ChapterGroup g : defs.groups().values()) {
            size += length(ChapterGroup.CODEC, g);
        }
        for (Chapter c : defs.chapters().values()) {
            size += length(Chapter.CODEC, c) + 200;
        }
        for (RewardTable t : defs.rewardTables().values()) {
            size += length(RewardTable.CODEC, t);
        }
        for (Quest q : defs.quests().values()) {
            // liste « toutes les quêtes » de l'éditeur et sommaire du livre : identifiant, chapitre, titre, statut, besoins
            size += 150 + q.title().toJson().toString().length() + 25 * q.dependencies().quests().size();
            if (chapter.equals(defs.chapterOfQuest().get(q.id()))) {
                size += length(Quest.CODEC, q) + 400 + 200 * (q.objectives().size() + q.rewards().size())
                        + 300 * q.dependencies().quests().size();
            }
        }
        return size;
    }
}
