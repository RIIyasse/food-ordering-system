package com.ilyasse.foodordering.common.domain.valueobject

/**
 * Preferences extracted from the customer's order notes. Every field is optional: notes usually mention
 * only some of them, so a missing value means "not requested", never an error.
 */
data class OrderPreferences(
    val removeIngredients: List<String> = emptyList(),
    val addIngredients: List<String> = emptyList(),
    val spiceLevel: SpiceLevel? = null,
    val specialInstructions: String? = null,
    val deliveryInstructions: String? = null,
)
