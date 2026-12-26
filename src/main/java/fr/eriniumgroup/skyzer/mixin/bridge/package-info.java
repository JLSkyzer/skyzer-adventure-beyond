/**
 * Ponts vers des mods facultatifs (config {@code skyzer_beyond.bridge.mixins.json}). Cibles nommées par leur texte : un mod
 * absent laisse son mixin de côté. Un point introuvable ne casse pas le jeu ; {@code -Dmixin.debug.countInjections=true}
 * en fait une erreur, à passer sur la copie du pack après chaque mise à jour de mod.
 */
package fr.eriniumgroup.skyzer.mixin.bridge;
