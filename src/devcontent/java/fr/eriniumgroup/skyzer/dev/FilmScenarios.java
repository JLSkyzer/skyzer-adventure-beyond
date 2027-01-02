package fr.eriniumgroup.skyzer.dev;

import java.util.List;

/** Registre des scénarios de film : un par jalon, ajouté avec le plan correspondant. */
public final class FilmScenarios {

    private static final List<FilmScenario> ALL = List.of(new M0aScenario(), new M0bScenario(), new M1Scenario(false), new M1Scenario(true), new M2Scenario(), new M3Scenario(),
            new M4Scenario("m4"), new M4Scenario("m4r1"), new M4Scenario("m4r2"), new Lot3Scenario(), new Lot4Scenario(), new Lot5Scenario(),
            new Lot6Scenario(), new Lot7Scenario(), new Lot8Scenario(), new Lot9Scenario(), new Lot10Scenario(), new PackScenario(false), new PackScenario(true), new MenusScenario(),
            new InventoryScenario(), new WarehouseScenario("entrepot"), new WarehouseScenario("entrepot-racks"), new WarehouseScenario("entrepot-fps"), new WarehouseAisleScenario(), new WarehouseSortScenario(), new WarehouseCraftScenario(), new WarehouseJeiScenario(), new WarehousePlanScenario(), new WarehouseAwayScenario(), new WarehouseFinishScenario(), new WarehouseComfortScenario(), new WarehouseCreateScenario("entrepot-9"), new WarehouseCreateScenario("entrepot-9-fin"), new WorldsScenario(), new InterfacesScenario("interfaces-pilotes"), new InterfacesScenario("interfaces"), new InterfacesScenario("interfaces-tailles"), new InterfacesScenario("interfaces-webdisplays"), new HugeBookScenario(), new CounterPricesScenario(), new BookLinesScenario());

    private FilmScenarios() {}

    public static FilmScenario byId(String id) {
        return ALL.stream().filter(s -> s.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("scénario de film inconnu : " + id));
    }
}
