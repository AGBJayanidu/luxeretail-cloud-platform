package com.luxeretail.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record StockReservationResponse(
        UUID orderId,
        Long productId,
        Integer quantity,
        BigDecimal unitPrice,
        String status
) {
}