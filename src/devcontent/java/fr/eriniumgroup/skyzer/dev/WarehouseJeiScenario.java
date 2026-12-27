package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.craft.AutomationMenu;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.GhostMenu;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Field;
import java.util.List;
import java.util.stream.IntStream;

import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;

/** Le « + » de JEI (S8.1), cliqué à la souris dans le vrai pack : grille, haut fourneau, broyeur de Mekanism. */
final class WarehouseJeiScenario extends WarehouseCraftScenario {

    private volatile String got = "";

    WarehouseJeiScenario() {
        super("entrepot-jei");
    }

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 6000);
        faire(s, "Un broyeur", mc -> server(mc, (l, p) -> l.setBlockAndUpdate(at(16, 0, WORK + 2), FilmActions.block("mekanism:crusher").defaultBlockState())), 3000);
        open(s, "La Station de craft", new BlockPos(TABLE_1, 0, WORK + 1), 2.9);
        plus(s, "minecraft:crafting", "minecraft:piston", "piston", "", "minecraft:piston");
        close(s);
        open(s, "La Station d'automatisation", CARDS, 2.9);
        plus(s, "minecraft:blasting", "minecraft:iron_ingot", "fonte", "minecraft:blast_furnace", "minecraft:iron_ingot");
        plus(s, "mekanism:crusher", "minecraft:gravel", "broyeur", "mekanism:crusher", "minecraft:gravel");
        plus(s, "minecraft:crafting", "minecraft:piston", "grille", "", "minecraft:piston");
        close(s);
    }

    private void plus(List<FilmStep> s, String type, String out, String photo, String machine, String made) {
        faire(s, "Recette " + type, mc -> Jei.show(type, out), 2500);
        photo(s, "jei-" + photo);
        faire(s, "Clic sur « + »", Jei::press, 2500);
        photo(s, "carte-" + photo);
        faire(s, "Lecture", mc -> server(mc, (l, p) -> {
            GhostMenu m = (GhostMenu) p.containerMenu;
            Card<ItemKey> c = m instanceof AutomationMenu a ? a.card(l) : Cards.table(l, IntStream.range(0, Card.GRID).mapToObj(m::ghost).toList());
            got = c == null ? "rien" : c.machine() + " > " + net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(c.result().key().stack(1).getItem());
        }), 700);
        faire(s, "Verdict", mc -> {
            LogManager.getLogger("skyzer-film").info("[film] JEI {} : {}", type, got);
            if (!FilmActions.painted(mc)) {
                throw new IllegalStateException("page perdue au retour de JEI");
            }
            if (!got.equals(machine + " > " + made)) {
                throw new IllegalStateException("« + » de " + type + " : " + got);
            }
        }, 100);
    }

    /** À part : ces classes n'existent que si JEI est là. */
    private static final class Jei {

        static void show(String type, String out) {
            IJeiRuntime rt = mezz.jei.common.Internal.getJeiRuntime();
            show(rt, rt.getRecipeManager().getRecipeType(new net.minecraft.resources.ResourceLocation(type)).orElseThrow(), new ItemStack(FilmActions.item(out)));
        }

        private static <T> void show(IJeiRuntime rt, RecipeType<T> type, ItemStack out) {
            IFocus<ItemStack> f = rt.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, out);
            List<T> all = rt.getRecipeManager().createRecipeLookup(type).limitFocus(List.of(f)).get().toList();
            rt.getRecipesGui().showRecipes(rt.getRecipeManager().getRecipeCategory(type), all, List.of(f));
        }

        /** Clique le bouton là où JEI l'a dessiné. */
        static void press(Minecraft mc) {
            try {
                Object layouts = mc.screen.getClass().getMethod("getRecipeLayouts").invoke(mc.screen);
                Object first = ((List<?>) read(layouts, "recipeLayoutsWithButtons")).get(0);
                for (Object b : (List<?>) read(first, "buttons")) {
                    if (read(b, "controller").getClass().getSimpleName().equals("RecipeTransferButtonController")) {
                        int[] r = new int[4];
                        String[] get = {"getX", "getY", "getWidth", "getHeight"};
                        for (int i = 0; i < 4; i++) {
                            r[i] = (int) b.getClass().getMethod(get[i]).invoke(b);
                        }
                        // JEI écoute les évènements de Forge, comme pour une vraie souris, pas l'écran
                        double x = r[0] + r[2] / 2D, y = r[1] + r[3] / 2D;
                        var sc = mc.screen;
                        net.minecraftforge.client.ForgeHooksClient.onScreenMouseClickedPre(sc, x, y, 0);
                        net.minecraftforge.client.ForgeHooksClient.onScreenMouseReleasedPre(sc, x, y, 0);
                        return;
                    }
                }
                throw new IllegalStateException("pas de bouton « + »");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("bouton « + » introuvable", e);
            }
        }

        private static Object read(Object o, String field) throws ReflectiveOperationException {
            Field f = o.getClass().getDeclaredField(field);
            f.setAccessible(true);
            return f.get(o);
        }
    }
}
