package com.pmorales.michi.link.data.model

import androidx.annotation.StringRes
import com.pmorales.michi.link.R

enum class CatBreed(
    val firestoreName: String,
    val assetPath: String,
    @param:StringRes val displayNameRes: Int,
) {
    DEFAULT_BREED("defaultBreed", "cats/default_cat.svg", R.string.cat_breed_default),
    EUROPEAN_ORANGE_WHITE(
        "europeanOrangeWhite",
        "cats/european_orange_white.svg",
        R.string.cat_breed_european_orange_white,
    ),
    PERSIAN("persian", "cats/persian.svg", R.string.cat_breed_persian),
    SIAMESE("siamese", "cats/siamese.svg", R.string.cat_breed_siamese),
    MAINE_COON("maineCoon", "cats/maine_coon.svg", R.string.cat_breed_maine_coon),
    RAGDOLL("ragdoll", "cats/ragdoll.svg", R.string.cat_breed_ragdoll),
    BRITISH_SHORTHAIR(
        "britishShorthair",
        "cats/british_shorthair.svg",
        R.string.cat_breed_british_shorthair,
    ),
    BENGAL("bengal", "cats/bengal.svg", R.string.cat_breed_bengal),
    RUSSIAN_BLUE("russianBlue", "cats/russian_blue.svg", R.string.cat_breed_russian_blue),
    SPHYNX("sphynx", "cats/sphynx.svg", R.string.cat_breed_sphynx);

    companion object {
        fun fromFirestore(raw: String?): CatBreed {
            if (raw.isNullOrBlank()) return DEFAULT_BREED
            return entries.firstOrNull {
                it.firestoreName.equals(raw.trim(), ignoreCase = true) ||
                    it.name.equals(raw.trim(), ignoreCase = true)
            } ?: DEFAULT_BREED
        }
    }
}
