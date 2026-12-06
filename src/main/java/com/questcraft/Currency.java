package com.questcraft;

import java.util.UUID;

/** CurrencySystem: единый баланс монет для всех NPC. Все операции выполняются только в серверном потоке. */
public final class Currency {
    private static final long MAX = Long.MAX_VALUE / 4;

    private Currency() {}

    public static long balance(UUID id) {
        return Data.get(id).coins;
    }

    public static boolean has(UUID id, long amount) {
        return amount >= 0 && balance(id) >= amount;
    }

    /** Добавляет монеты. Отрицательные и нулевые суммы игнорируются. */
    public static boolean add(UUID id, long amount) {
        if (amount <= 0) return false;
        Data.PlayerData pd = Data.get(id);
        pd.coins = Math.min(MAX, pd.coins + amount);
        return true;
    }

    /** Списывает монеты, только если хватает. Баланс никогда не уходит в минус. */
    public static boolean take(UUID id, long amount) {
        if (amount <= 0) return false;
        Data.PlayerData pd = Data.get(id);
        if (pd.coins < amount) return false;
        pd.coins -= amount;
        return true;
    }
}
