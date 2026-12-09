package fr.eriniumgroup.skyzer.shop;

/** Une ligne de panier : l'id d'un article et une quantité. Jamais de prix : le serveur recalcule tout. */
public record CartLine(String articleId, int count) {}
