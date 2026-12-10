package fr.eriniumgroup.skyzer.world.block;

import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.GeodeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;

/** Géode de Sève : la géode vanilla, tant que le contenu est activé. */
public final class SapGeodeFeature extends GeodeFeature {

    public SapGeodeFeature() {
        super(GeodeConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<GeodeConfiguration> context) {
        return WorldFlags.enabled(WorldFlags.SAP_GEODES) && super.place(context);
    }
}
