package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import fr.eriniumgroup.skyzer.space.equipment.Appearance;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentSlotKind;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Équipement spatial (M16). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpaceEquipmentGameTests {

    private SpaceEquipmentGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "m16Interrupteur")
    public static void coupeParDefautLeMenuNeSouvrePas(GameTestHelper h) {
        h.assertTrue(!WorldFlags.ENABLE_SPACE.get(), "l'espace doit être coupé par défaut");
        ServerPlayer p = TestPlayers.join(h, "m16Ferme");
        SpaceEquipmentMenu.open(p);
        boolean opened = p.containerMenu instanceof SpaceEquipmentMenu;
        TestPlayers.leave(p);
        h.assertTrue(!opened, "menu ouvert à interrupteur coupé");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m16Sauvegarde")
    public static void lequipementSurvitAUnAllerRetourNbt(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "m16Nbt");
        SpaceEquipment eq = SpaceEquipment.of(p).orElseThrow(() -> new AssertionError("capacité absente"));
        eq.items().setStackInSlot(EquipmentSlotKind.MASK.index(), new ItemStack(SpaceContent.OXYGEN_MASK.get()));
        eq.setAppearance(Appearance.ARMOR);
        SpaceEquipment copy = new SpaceEquipment();
        copy.load(eq.save());
        boolean same = copy.items().getStackInSlot(EquipmentSlotKind.MASK.index()).is(SpaceContent.OXYGEN_MASK.get())
                && copy.appearance() == Appearance.ARMOR;
        TestPlayers.leave(p);
        h.assertTrue(same, "contenu perdu à la relecture");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m16Cases")
    public static void lesCasesRefusentLesIntrusEtLeShiftClicNeDuplique(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "m16Cases");
        SpaceEquipment eq = SpaceEquipment.of(p).orElseThrow(() -> new AssertionError("capacité absente"));
        SpaceEquipmentMenu menu = new SpaceEquipmentMenu(99, p.getInventory());
        boolean refused = !menu.getSlot(EquipmentSlotKind.MASK.index()).mayPlace(new ItemStack(Items.DIRT));
        p.getInventory().setItem(9, new ItemStack(SpaceContent.OXYGEN_MASK.get()));
        menu.quickMoveStack(p, EquipmentSlotKind.SIZE);
        int inEquipment = eq.items().getStackInSlot(EquipmentSlotKind.MASK.index()).getCount();
        int inInventory = p.getInventory().countItem(SpaceContent.OXYGEN_MASK.get());
        TestPlayers.leave(p);
        h.assertTrue(refused, "de la terre acceptée dans la case du masque");
        h.assertTrue(inEquipment == 1 && inInventory == 0, "masque : " + inEquipment + " équipé, " + inInventory + " en sac");
        h.succeed();
    }
}
