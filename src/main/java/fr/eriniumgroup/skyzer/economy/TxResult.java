package fr.eriniumgroup.skyzer.economy;

import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

public record TxResult(boolean ok, long balanceAfter, @Nullable Component error) {

    public static TxResult ok(long balance) {
        return new TxResult(true, balance, null);
    }

    public static TxResult fail(long balance, Component error) {
        return new TxResult(false, balance, error);
    }
}
