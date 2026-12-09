package fr.eriniumgroup.skyzer.economy;

import java.util.UUID;

public record BalanceEntry(UUID uuid, String name, long cents) {}
