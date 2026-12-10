package fr.eriniumgroup.skyzer.exchange.directory;

import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.UUID;

/** Un Étal tel que l'annuaire le connaît : relevé à sa dernière mise à jour. */
public record DirectoryEntry(String dimId, BlockPos pos, UUID owner, String ownerName, String stallName,
                             List<Listing> listings, long updatedAt) {

    public DirectoryEntry {
        listings = List.copyOf(listings);
    }

    /** {@code itemName} est la clé de description ; {@code stockLots} vaut -1 pour un rachat. */
    public record Listing(String itemId, String itemName, int lotSize, long pricePerLotCents, OfferMode mode,
                          long stockLots) {}
}
