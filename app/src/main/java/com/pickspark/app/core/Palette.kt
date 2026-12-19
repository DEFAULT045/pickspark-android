package com.pickspark.app.core

/** 发色 / 瞳色色板（移植自 src/main.js 的 SWATCH / EXTRA_HAIR_HEX / EYE_PALETTE） */
object Palette {
    val SWATCH: Map<String, String> = linkedMapOf(
        // 基础
        "black_hair" to "#211C17", "brown_hair" to "#6B4A2F", "blonde_hair" to "#E3BE58", "silver_hair" to "#BFC3C9", "white_hair" to "#F4EFE2",
        "red_hair" to "#C1332B", "blue_hair" to "#3C63C7", "pink_hair" to "#E995AE", "purple_hair" to "#7C4BA0", "green_hair" to "#3F8F52",
        "grey_hair" to "#8E8D88", "orange_hair" to "#E08A2E", "aqua_hair" to "#3FB6B0",
        // 特殊
        "two-tone_hair" to "linear-gradient(135deg,#211C17 0 48%,#F4EFE2 48% 100%)",
        "gradient_hair" to "linear-gradient(135deg,#E995AE,#8FB2E3)",
        "streaked_hair" to "linear-gradient(120deg,#3C63C7 0 26%,#E3BE58 26% 52%,#E995AE 52% 74%,#211C17 74%)",
        "colored_inner_hair" to "linear-gradient(180deg,#F4EFE2 0 46%,#E995AE 46%)",
        "split-color_hair" to "linear-gradient(90deg,#211C17 50%,#E3BE58 50%)",
        "rainbow_hair" to "conic-gradient(from 210deg,#D23A20,#F2B63C,#3F8F52,#3C63C7,#7C4BA0,#E995AE,#D23A20)",
        "gradient_pink_hair" to "linear-gradient(135deg,#E995AE,#F4C1CE)",
        "gradient_blue_hair" to "linear-gradient(135deg,#3C63C7,#8FB2E3)",
        "pink_highlights" to "linear-gradient(120deg,#E995AE 0 38%,#211C17 38%)",
        "blue_highlights" to "linear-gradient(120deg,#3C63C7 0 38%,#211C17 38%)",
        "inner_pink_highlights" to "linear-gradient(180deg,#6B4A2F 0 56%,#E995AE 56%)",
        "inner_blue_highlights" to "linear-gradient(180deg,#6B4A2F 0 56%,#3C63C7 56%)",
        "split_color_hair_deep" to "linear-gradient(90deg,#D23A20 50%,#2039B8 50%)",
        "multicolored_hair" to "conic-gradient(from 40deg,#D23A20,#F2B63C,#3F8F52,#3C63C7,#7C4BA0,#D23A20)",
        // 金 / 银 / 白 / 灰
        "platinum_blonde_hair" to "#F0E3B8", "ash_blonde_hair" to "#C9B98F", "strawberry_blonde_hair" to "#E8A884", "honey_blonde_hair" to "#E8C468",
        "sandy_blonde_hair" to "#D8B878", "grey_blonde_hair" to "#CFC39E", "pale_blonde_hair" to "#F3E3A6", "flaxen_hair" to "#DCC48A",
        "silver_white_hair" to "#E2E1DC", "platinum_white_hair" to "#EFE8D6", "ash_white_hair" to "#CBCAC2", "pearl_white_hair" to "#EFE9DC",
        "smoky_grey_hair" to "#6E6E6C",
        // 蓝 / 青
        "dark_blue_hair" to "#24397A", "light_blue_hair" to "#8FB2E3", "navy_blue_hair" to "#1C2A55", "blue_black_hair" to "#141A2E",
        "grey_blue_hair" to "#7C8FA6", "dusty_blue_hair" to "#7F97AC", "indigo_hair" to "#3C3F8F", "sapphire_hair" to "#2956B3", "ice_blue_hair" to "#BCE0EE",
        "lake_blue_hair" to "#3E86B8", "black_blue_hair" to "#1A2338", "teal_hair" to "#2A9D8F", "blue_green_hair" to "#2E9C97", "cyan_green_hair" to "#37B5A8",
        "dark_teal_hair" to "#1F5A55",
        // 绿
        "mint_hair" to "#9FD8B4", "mint_green_hair" to "#A7D8BD", "lime_hair" to "#B7E34A", "lime_green_hair" to "#B2DC6A", "olive_hair" to "#7A8A3A",
        "olive_green_hair" to "#7F9048", "emerald_hair" to "#1F8A5B", "dark_green_hair" to "#285C3D", "apple_green_hair" to "#8CC84B", "light_green_hair" to "#A8D8A0",
        // 红 / 粉 / 橙 / 黄
        "crimson_hair" to "#A3182A", "scarlet_hair" to "#D2361F", "wine_red_hair" to "#722030", "rose_red_hair" to "#C2305A", "dark_red_hair" to "#8A1F1F",
        "peach_red_hair" to "#E0684F", "purple_red_hair" to "#9B2B4C", "maroon_hair" to "#6E2B2B", "maroon_brown_hair" to "#5B2A26", "auburn_hair" to "#7E3B22",
        "rose_hair" to "#E58CA2", "peach_hair" to "#F4B79A", "peach_pink_hair" to "#F1B3B5", "sakura_pink_hair" to "#F4C1CE", "misty_pink_hair" to "#E7B8C2",
        "magenta_pink_hair" to "#D2438C", "rose_gold_hair" to "#D89A86", "coral_hair" to "#F08A7A", "apricot_hair" to "#F0B183",
        "lemon_yellow_hair" to "#EBEA7E", "pale_yellow_hair" to "#F0E3A0", "honey_hair" to "#DDA94A",
        // 棕
        "light_brown_hair" to "#B08968", "dark_brown_hair" to "#4A3223", "chestnut_hair" to "#6E3F2B", "chestnut_brown_hair" to "#6D4430",
        "caramel_hair" to "#B5763E", "caramel_brown_hair" to "#9A6235", "chocolate_hair" to "#5B3A28", "chocolate_brown_hair" to "#5C3B2A",
        "honey_brown_hair" to "#8A5A47", "mocha_hair" to "#7A5A45", "milk_tea_hair" to "#C3A382", "milk_brown_hair" to "#A98D6F", "cool_brown_hair" to "#6E5A4C",
        // 紫
        "lavender_hair" to "#B9A3D9", "violet_hair" to "#6A4FB3", "lilac_hair" to "#C7B0E0", "deep_purple_hair" to "#4B2B6B", "black_purple_hair" to "#2B1E38",
        "grey_purple_hair" to "#8E8299", "taro_purple_hair" to "#A88FB8", "light_purple_hair" to "#C2A9DC", "magenta_hair" to "#C22B7A",
        // 瞳色
        "black_eyes" to "#211C17", "brown_eyes" to "#6B4A2F", "blue_eyes" to "#3C63C7", "red_eyes" to "#C1332B", "green_eyes" to "#3F8F52",
        "yellow_eyes" to "#E8C63C", "purple_eyes" to "#7C4BA0", "pink_eyes" to "#E995AE", "orange_eyes" to "#E08A2E", "grey_eyes" to "#8E8D88", "aqua_eyes" to "#3FB6B0",
    )

    val EXTRA_HAIR_HEX: Map<String, String> = linkedMapOf(
        "rainbow_highlights" to "conic-gradient(from 40deg,#D23A20,#F2B63C,#3F8F52,#3C63C7,#7C4BA0,#E995AE,#D23A20)",
        "silver_highlights" to "#C7C9CE",
    )

    val EYE_PALETTE: List<Pair<String, String>> = listOf(
        "blue_eyes" to "#3C63C7", "red_eyes" to "#C1332B", "green_eyes" to "#3F8F52", "yellow_eyes" to "#E8C63C",
        "purple_eyes" to "#7C4BA0", "brown_eyes" to "#6B4A2F", "black_eyes" to "#211C17", "grey_eyes" to "#8E8D88",
        "orange_eyes" to "#E08A2E", "pink_eyes" to "#E995AE", "aqua_eyes" to "#3FB6B0",
        "amber_eyes" to "#E0A030", "golden_eyes" to "#D9A93E", "silver_eyes" to "#BFC3C9", "blood_red_eyes" to "#A3182A",
        "wine_red_eyes" to "#722030", "violet_eyes" to "#6A4FB3", "ice_blue_eyes" to "#BCE0EE", "lake_blue_eyes" to "#3E86B8",
        "emerald_eyes" to "#1F8A5B", "lemon_eyes" to "#EBEA7E", "multicolored_eyes" to "#C9A7E0", "grey_eyes_deep" to "#6E6E6C",
        "brown_eyes_deep" to "#4A3223", "black_eyes_deep" to "#14141A", "gradient_eyes" to "linear-gradient(135deg,#E995AE,#8FB2E3)",
        "starry_sky_eyes" to "linear-gradient(135deg,#24397A,#7C4BA0)", "galaxy_eyes" to "linear-gradient(135deg,#2B1E38,#C22B7A)",
        "rainbow_eyes" to "conic-gradient(from 40deg,#D23A20,#F2B63C,#3F8F52,#3C63C7,#7C4BA0,#E995AE,#D23A20)",
    )

    /** CSS 背景串 → 近似纯色（Compose 无 CSS 渐变解析；取串中第一个 # 色） */
    fun approxColor(s: String): String {
        if (!s.startsWith("linear-gradient") && !s.startsWith("conic-gradient")) return s
        val m = Regex("#[0-9A-Fa-f]{6}").find(s)
        return m?.value ?: "#B9B1A0"
    }
}
