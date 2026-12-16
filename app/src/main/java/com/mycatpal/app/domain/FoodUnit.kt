package com.mycatpal.app.domain

/** The fixed unit of a food, taken from the manufacturer's declaration (SPEC §2). Never converted. */
enum class FoodUnit {
    /** Energy is declared per 100 g. */
    G,

    /** Energy is declared per 100 ml. */
    ML,

    /** Energy is declared per 1 piece. */
    PIECE
}
