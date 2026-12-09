package fr.eriniumgroup.skyzer.shop.catalog;

/** Requête de la liste : {@code category} vide = toutes ; {@code page} compte à partir de 0 ; {@code sellTab} = onglet Vendre. */
public record ShopQuery(String text, String category, ShopSort sort, int page, boolean sellTab) {

    public ShopQuery {
        text = text == null ? "" : text;
        category = category == null ? "" : category;
        sort = sort == null ? ShopSort.NAME : sort;
        page = Math.max(0, page);
    }
}
