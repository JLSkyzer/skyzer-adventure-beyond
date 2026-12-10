package fr.eriniumgroup.skyzer.space.rocket;

import earth.terrarium.adastra.common.items.vehicles.RocketItem;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class SkyzerRocketItem extends RocketItem {

    public SkyzerRocketItem() {
        super(() -> SpaceContent.TIER_5_ROCKET.get(), new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        fr.eriniumgroup.skyzer.client.space.SpaceItemExtensions.rocket(consumer);
    }
}
