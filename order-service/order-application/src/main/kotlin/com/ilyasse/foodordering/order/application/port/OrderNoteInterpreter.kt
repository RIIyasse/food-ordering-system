package com.ilyasse.foodordering.order.application.port

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences

interface OrderNoteInterpreter {
    fun interpret(orderNotes: String): OrderPreferences?;
}