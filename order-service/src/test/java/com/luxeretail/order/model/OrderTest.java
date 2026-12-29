package com.luxeretail.order.model;

import com.luxeretail.order.enums.OrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class OrderTest {
    @Test
    void confirmedOrderUsesExactDecimalArithmetic() {
        Order order = new Order(1L, "Test Customer", 3, new BigDecimal("19.99"));
        assertEquals(new BigDecimal("59.97"), order.getTotalPrice());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertFalse(order.isCancellationClaimed());
    }
}
