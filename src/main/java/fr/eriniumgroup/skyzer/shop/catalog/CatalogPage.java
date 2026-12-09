package fr.eriniumgroup.skyzer.shop.catalog;

import java.util.List;

/** Une page de résultats ; {@code page} est ramenée dans {@code [0, pages-1]}, {@code pages ≥ 1}. */
public record CatalogPage(List<Article> items, int page, int pages, int total) {}
