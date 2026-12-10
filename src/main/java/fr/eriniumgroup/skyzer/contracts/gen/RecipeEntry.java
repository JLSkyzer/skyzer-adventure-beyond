package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.List;
import java.util.Set;

public record RecipeEntry(String id, String type, Set<String> outputs, List<InputSpec> inputs) {}
