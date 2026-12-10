package fr.eriniumgroup.skyzer.contracts.category;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ContractCategories {

    private static final Map<String, ContractCategory> CATEGORIES = new LinkedHashMap<>();

    private ContractCategories() {}

    public static synchronized void register(ContractCategory category) {
        if (category.id() == null || !category.id().matches("[a-z0-9_]{1,32}")) {
            throw new IllegalArgumentException("identifiant de catégorie invalide : " + category.id());
        }
        if (CATEGORIES.putIfAbsent(category.id(), category) != null) {
            throw new IllegalArgumentException("catégorie déjà enregistrée : " + category.id());
        }
    }

    public static synchronized List<ContractCategory> all() {
        return new ArrayList<>(CATEGORIES.values());
    }
}
