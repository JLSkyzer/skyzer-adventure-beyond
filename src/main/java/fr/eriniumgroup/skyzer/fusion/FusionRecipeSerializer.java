package fr.eriniumgroup.skyzer.fusion;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

/** Lecture JSON et réseau des recettes {@code skyzer_beyond:fusion}, bornes comprises. */
public final class FusionRecipeSerializer implements RecipeSerializer<FusionRecipe> {

    private static final int MAX_AMOUNT = 100_000_000;

    @Override
    public FusionRecipe fromJson(ResourceLocation id, JsonObject json) {
        List<CountedIngredient> inputs = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "inputs")) {
            JsonObject o = GsonHelper.convertToJsonObject(e, "inputs");
            Ingredient ingredient = Ingredient.fromJson(GsonHelper.getNonNull(o, "ingredient"));
            inputs.add(new CountedIngredient(ingredient, bounded(o, "count", 1, 1, 64)));
        }
        if (inputs.isEmpty() || inputs.size() > FusionRecipe.INPUT_SLOTS) {
            throw new JsonSyntaxException("inputs: 1 to " + FusionRecipe.INPUT_SLOTS + " entries expected");
        }
        ItemStack result = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
        return new FusionRecipe(id, List.copyOf(inputs), GsonHelper.getAsBoolean(json, "requires_hearts", false),
                bounded(json, "mana", 0, 0, MAX_AMOUNT), bounded(json, "energy", 0, 0, MAX_AMOUNT),
                bounded(json, "min_rpm", 0, 0, 256), bounded(json, "time", 200, 1, 72_000), result);
    }

    private static int bounded(JsonObject o, String key, int def, int min, int max) {
        int v = GsonHelper.getAsInt(o, key, def);
        if (v < min || v > max) {
            throw new JsonSyntaxException(key + " out of range [" + min + ", " + max + "]: " + v);
        }
        return v;
    }

    @Override
    public FusionRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), FusionRecipe.INPUT_SLOTS);
        List<CountedIngredient> inputs = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            inputs.add(new CountedIngredient(Ingredient.fromNetwork(buf), buf.readVarInt()));
        }
        return new FusionRecipe(id, List.copyOf(inputs), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readItem());
    }

    @Override
    public void toNetwork(FriendlyByteBuf buf, FusionRecipe r) {
        buf.writeVarInt(r.inputs().size());
        for (CountedIngredient in : r.inputs()) {
            in.ingredient().toNetwork(buf);
            buf.writeVarInt(in.count());
        }
        buf.writeBoolean(r.requiresHearts());
        buf.writeVarInt((int) r.mana());
        buf.writeVarInt((int) r.energy());
        buf.writeVarInt(r.minRpm());
        buf.writeVarInt(r.time());
        buf.writeItem(r.result());
    }
}
