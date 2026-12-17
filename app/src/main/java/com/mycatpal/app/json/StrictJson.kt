package com.mycatpal.app.json

import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** JSON settings for untrusted files and pasted text: no unknown keys, no leniency, no coercion. */
val strictJson = Json {
    ignoreUnknownKeys = false
    isLenient = false
    explicitNulls = true
    coerceInputValues = false
    allowSpecialFloatingPointValues = false
}

/** The text as one JSON object, or null when it is not valid JSON or not an object. */
fun parseJsonObject(text: String): JsonObject? = try {
    strictJson.parseToJsonElement(text) as? JsonObject
} catch (e: SerializationException) {
    null
}

/** True when [key] holds exactly the string [expected]. */
fun JsonObject.hasString(key: String, expected: String): Boolean {
    val value = this[key] as? JsonPrimitive
    return value != null && value.isString && value.content == expected
}

/** True when [key] holds exactly the whole number [expected] (not a string, not a fraction). */
fun JsonObject.hasInt(key: String, expected: Int): Boolean {
    val value = this[key] as? JsonPrimitive
    return value != null && !value.isString && value.intOrNull == expected
}

/**
 * The JSON decoder accepts numbers and booleans written as strings ("85"); untrusted input must
 * not. Checks every present value against the expected kind; missing keys are left to the decoder.
 */
fun hasStrictTypes(element: JsonElement, descriptor: SerialDescriptor): Boolean {
    if (element is JsonNull) return descriptor.isNullable
    return when (descriptor.kind) {
        StructureKind.CLASS ->
            element is JsonObject &&
                (0 until descriptor.elementsCount).all { i ->
                    val value = element[descriptor.getElementName(i)]
                    value == null || hasStrictTypes(value, descriptor.getElementDescriptor(i))
                }

        StructureKind.LIST ->
            element is JsonArray &&
                element.all { hasStrictTypes(it, descriptor.getElementDescriptor(0)) }

        PrimitiveKind.STRING -> element is JsonPrimitive && element.isString

        is PrimitiveKind -> element is JsonPrimitive && !element.isString

        else -> false
    }
}
