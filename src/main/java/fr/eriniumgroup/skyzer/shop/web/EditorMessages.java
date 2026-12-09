package fr.eriniumgroup.skyzer.shop.web;

import java.util.List;

/** Codes des messages de l'éditeur : clés {@code skyzer_beyond.shop.editor.msg.<code>} (contrôlées par un test JUnit). */
public final class EditorMessages {

    public static final List<String> CODES = List.of("saved", "deleted", "categories_saved", "not_staff", "invalid_id",
            "invalid_price", "invalid_number", "invalid_category", "invalid_text", "no_template", "unknown_article",
            "category_in_use", "io_error", "invalid_icon", "sell_above_buy");

    private EditorMessages() {}
}
