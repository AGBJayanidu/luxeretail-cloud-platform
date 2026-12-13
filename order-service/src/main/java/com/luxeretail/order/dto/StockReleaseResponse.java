package com.luxeretail.order.dto;

import java.util.UUID;

public record StockReleaseResponse(
        UUID orderId,
        String status
) {
}