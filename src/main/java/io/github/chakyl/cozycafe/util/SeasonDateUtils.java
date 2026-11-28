package io.github.chakyl.cozycafe.util;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Locale;

public class SeasonDateUtils {
    private static final String SERENE_SEASONS_MOD_ID = "sereneseasons";
    private static boolean reflectionInitialized = false;
    private static Method getSeasonStateMethod = null;
    private static Method getSeasonMethod = null;

    private static void initReflection() {
        if (reflectionInitialized) {
            return;
        }
        reflectionInitialized = true;
        if (!ModList.get().isLoaded(SERENE_SEASONS_MOD_ID)) {
            return;
        }
        try {
            Class<?> seasonHelperClass = Class.forName("sereneseasons.api.season.SeasonHelper");
            getSeasonStateMethod = seasonHelperClass.getMethod("getSeasonState", Level.class);
            Class<?> seasonStateClass = Class.forName("sereneseasons.api.season.ISeasonState");
            getSeasonMethod = seasonStateClass.getMethod("getSeason");
        } catch (Throwable ignored) {
            getSeasonStateMethod = null;
            getSeasonMethod = null;
        }
    }

    public static String getCurrentSeasonKey(Level level) {
        if (level == null) {
            return "";
        }
        initReflection();
        if (getSeasonStateMethod == null || getSeasonMethod == null) {
            return "";
        }
        try {
            Object seasonState = getSeasonStateMethod.invoke(null, level);
            if (seasonState == null) {
                return "";
            }
            Object season = getSeasonMethod.invoke(seasonState);
            if (season instanceof Enum<?> seasonEnum) {
                return seasonEnum.name().toLowerCase(Locale.ROOT);
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    public static Component formatSessionDate(int minecraftDay, String seasonKey) {
        int safeDay = Math.max(1, minecraftDay);
        if (seasonKey != null && !seasonKey.isEmpty()) {
            Component seasonName = Component.translatable("gui.cozycafe.season." + seasonKey);
            return Component.translatable("gui.cozycafe.finance.date.season", seasonName, safeDay);
        }
        return Component.translatable("gui.cozycafe.finance.date.day", safeDay);
    }
}
