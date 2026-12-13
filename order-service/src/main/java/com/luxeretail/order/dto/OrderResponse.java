package com.luxeretail.order.dto;

import com.luxeretail.order.enums.OrderStatus;
import com.luxeretail.order.model.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(

        UUID id,
        Long productId,
        String customerName,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        OrderStatus status,
        Instant createdAt,
        Instant updatedAt,
        boolean stockUpdateUnresolved

) {

    public static OrderResponse from(Order order) {

        return new OrderResponse(
                order.getId(),
                order.getProductId(),
                order.getCustomerName(),
                order.getQuantity(),
                order.getUnitPrice(),
                order.getTotalPrice(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                order.isStockUpdateUnresolved()
        );
    }
}