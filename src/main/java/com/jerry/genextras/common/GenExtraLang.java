package com.jerry.genextras.common;

import com.jerry.mekextras.MekanismExtras;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.api.text.ILangEntry;
import net.minecraft.Util;

@NothingNullByDefault
public enum GenExtraLang implements ILangEntry {
    NAQUADAH_REACTOR("reactor", "naquadah_reactor"),
    NAQUADAH_REACTOR_COOLANT("reactor", "coolant"),
    NAQUADAH_REACTOR_OUTPUT("reactor", "output"),
    NAQUADAH_REACTOR_AIR_COOLING("reactor", "air_cooling"),
    NAQUADAH_REACTOR_FUEL_COUNT("reactor", "fuel_count"),
    NAQUADAH_REACTOR_CONSUMPTION_RATE("reactor", "consumption_rate"),
    NAQUADAH_REACTOR_OUTPUT_RATE("reactor", "output_rate"),
    NAQUADAH_REACTOR_COOLANT_COUNT("reactor", "coolant_count"),

    //JEI
    RECIPE_VIEWER_INFO_POLONIUM_CONTAINING_SOLUTION("info", "jei.polonium_containing_solution"),

    //Description
    DESCRIPTION_NAQUADAH_REACTOR_CONTROLLER("description", "naquadah_reactor_controller"),
    DESCRIPTION_NAQUADAH_REACTOR_CASING("description", "naquadah_reactor_casing"),
    DESCRIPTION_NAQUADAH_REACTOR_PORT("description", "naquadah_reactor_port");

    private final String key;

    GenExtraLang(String type, String path) {
        this(Util.makeDescriptionId(type, MekanismExtras.rl(path)));
    }

    GenExtraLang(String key) {
        this.key = key;
    }

    @Override
    public String getTranslationKey() {
        return key;
    }
}
