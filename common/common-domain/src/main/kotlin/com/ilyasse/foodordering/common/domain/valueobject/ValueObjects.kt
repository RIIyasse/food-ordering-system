package com.ilyasse.foodordering.common.domain.valueobject

public enum class OrderStatus { PENDING, PAID, APPROVED, CANCELLING, CANCELLED }
public enum class PaymentStatus { COMPLETED, CANCELLED,  FAILED }
public enum class PaymentOrderStatus { PENDING, CANCELLED }
public enum class RestaurantOrderStatus { PAID }
public enum class OrderApprovalStatus { APPROVED, REJECTED}
public enum class SpiceLevel { NONE, LITTLE, MEDIUM, HIGH}