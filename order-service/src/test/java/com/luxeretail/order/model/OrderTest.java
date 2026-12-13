package com.luxeretail.order.model;

import com.luxeretail.order.enums.OrderStatus;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class OrderTest {

    @Test
    void shouldConfirmOrderAndCalculateTotalPrice() {

        Order order = new Order(
                1L, "Test Customer", 2);

        assertEquals(
                OrderStatus.PENDING,
                order.getStatus());

        order.confirm(new BigDecimal("7500.00"));

        assertEquals(
                OrderStatus.CONFIRMED,
                order.getStatus());

        assertEquals(
                new BigDecimal("15000.00"),
                order.getTotalPrice());
    }

    @Test
    void shouldRejectCancellationOfPendingOrder() {

        Order order = new Order(
                1L, "Test Customer", 2);

        assertThrows(
                IllegalStateException.class,
                order::requestCancellation);

        assertEquals(
                OrderStatus.PENDING,
                order.getStatus());
    }
}