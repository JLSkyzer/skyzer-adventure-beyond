package fr.eriniumgroup.skyzer.shop.catalog;

import java.util.List;

/** Résultat d'une lecture du dossier du catalogue, avec les avertissements à afficher au staff. */
public record LoadReport(ShopCatalog catalog, List<String> warnings) {}
