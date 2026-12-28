package fr.eriniumgroup.skyzer.shop;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Résultat d'un rachat : crédit, objets refusés (à rendre au joueur) et lignes vendues.
 *
 * @param limited une partie est refusée parce que la limite de vente du jour est atteinte
 */
public record SaleResult(long creditedCents, List<ItemStack> rejected, List<OrderLine> sold, boolean limited) {}
