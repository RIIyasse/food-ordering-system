package com.ilyasse.foodordering.common.domain.valueobject

data class OrderPreferences(
    val removeIngredients: List<String>,
    val addIngredients: List<String>,
    val spiceLevel: SpiceLevel,
    val specialInstructions : String,
    val deliveryInstructions : String,
    ) {
}