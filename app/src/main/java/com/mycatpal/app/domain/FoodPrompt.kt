package com.mycatpal.app.domain

/** Food contract name and version (SPEC §7); the prompt and the parser must agree on both. */
const val FOOD_SCHEMA = "mycatpal.food"
const val FOOD_VERSION = 1

/**
 * The "food from packaging" prompt the user copies into an external AI chat together with photos
 * of the package (SPEC §3.6). The AI takes the energy from the label, else from official data
 * online, else estimates it from the analytical constituents (agreed with the owner: EU labels
 * rarely print kcal). English only on purpose: it is an instruction for the AI and shows the exact
 * JSON the parser accepts.
 */
fun foodFromPackagingPrompt(): String =
    """
    I will attach photos of a cat food package (front and label). Find its energy content and reply with only the JSON object below, filled in. No other text, no explanation, no code block.

    {"schema":"$FOOD_SCHEMA","version":$FOOD_VERSION,"name":"…","brand":"…","unit":"g|ml|piece","kcal_per_100":null,"kcal_per_piece":null,"notes":"…"}

    Where the energy value comes from, in this order:
    1. The energy printed on the label (kcal, or kJ divided by 4.184).
    2. Search online for the exact product: the manufacturer's official page first, then a shop listing. It must be the same product line, same flavour and package size, and the same type (wet or dry). If you are not sure it is the same product, do not use it.
    3. Estimate from the analytical constituents on the label (protein, fat, fibre, ash, moisture in %), with the modified Atwater formula: kcal per 100 g = 3.5 × protein + 8.5 × fat + 3.5 × carbohydrate, where carbohydrate = 100 − protein − fat − fibre − ash − moisture (use 0 if negative). If ash is not listed, assume 2.5 for wet food and 7 for dry food. If moisture is not listed, assume 80 for wet food and 10 for dry food. Round to one decimal.
    If none of these gives a value (for example protein or fat is not listed), use null for both energy fields.

    Rules:
    - name: the product name as printed, with the flavour. brand: the brand as printed, or null.
    - unit: "g" (kcal per 100 g), "ml" (kcal per 100 ml) or "piece" (kcal per piece, stick, treat or sachet). Use "piece" only when the label or the manufacturer gives kcal per piece; an estimate from step 3 is always "g".
    - Fill only the energy field that matches the unit: kcal_per_100 for g and ml, kcal_per_piece for piece. The other one stays null.
    - If the value is given per kg or per litre, divide by 10 to get kcal per 100 g or per 100 ml. Never convert between g, ml and pieces.
    - Use numbers, not text, for energy values.
    - notes: start with the source of the energy value: "source: label", "source: <web address>" or "source: estimate from analytical constituents". Then, if useful, a short note such as life stage or package size. Use null only when both energy fields are null.
    - Write name, brand and notes in the language printed on the package.
    """.trimIndent()
