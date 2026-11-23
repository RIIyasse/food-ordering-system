package com.ilyasse.foodordering.order.application.service.ports.output.ai

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences

interface OrderNoteInterpreter {
    fun interpret(orderNotes: String): OrderPreferences?;
}