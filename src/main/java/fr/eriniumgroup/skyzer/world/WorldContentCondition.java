package fr.eriniumgroup.skyzer.world;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;

/** Condition de datapack {@code skyzer_beyond:world_content} : vraie si le contenu nommé est activé. */
public record WorldContentCondition(String content) implements ICondition {

    public static final ResourceLocation ID = SkyzerBeyond.id("world_content");

    public static final IConditionSerializer<WorldContentCondition> SERIALIZER = new IConditionSerializer<>() {
        @Override
        public void write(JsonObject json, WorldContentCondition value) {
            json.addProperty("content", value.content);
        }

        @Override
        public WorldContentCondition read(JsonObject json) {
            return new WorldContentCondition(GsonHelper.getAsString(json, "content"));
        }

        @Override
        public ResourceLocation getID() {
            return ID;
        }
    };

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public boolean test(IContext context) {
        return WorldFlags.enabled(content);
    }
}
