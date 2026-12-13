package com.luxeretail.order.dto;

import java.util.UUID;

public record StockReservationRequest(
        UUID orderId,
        Long productId,
        Integer quantity
) {
}