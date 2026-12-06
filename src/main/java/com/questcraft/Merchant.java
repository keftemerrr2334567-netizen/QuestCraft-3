package com.questcraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** MerchantSystem: ротация запросов Черрика по таймеру. */
public final class Merchant {
    private Merchant() {}

    public static long refreshMillis() {
        return Config.get().refreshMinutes * 60_000L;
    }

    /** Обновляет набор запросов, если истёк таймер или конфиг изменился. */
    public static void ensureCycle() {
        Data.State st = Data.state();
        Config cfg = Config.get();
        int poolSize = cfg.cherrikPool.size();
        long now = System.currentTimeMillis();
        boolean invalid = st.activeOffers.isEmpty() || st.activeOffers.stream().anyMatch(i -> i < 0 || i >= poolSize);
        if (poolSize == 0) {
            st.activeOffers.clear();
            return;
        }
        if (invalid || now - st.cycleStart >= refreshMillis() || st.cycleStart > now) {
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < poolSize; i++) all.add(i);
            Collections.shuffle(all);
            st.activeOffers = new ArrayList<>(all.subList(0, Math.min(cfg.offersShown, poolSize)));
            st.cycle++;
            st.cycleStart = now;
        }
    }

    public static long millisLeft() {
        return Math.max(0, Data.state().cycleStart + refreshMillis() - System.currentTimeMillis());
    }

    /** Счётчик продаж игрока сбрасывается при смене цикла. */
    public static void syncPlayerCycle(Data.PlayerData pd) {
        if (pd.soldCycle != Data.state().cycle) {
            pd.sold.clear();
            pd.soldCycle = Data.state().cycle;
        }
    }
}
