package com.luxeretail.order.dto;

import java.util.UUID;

public record StockReleaseRequest(
        UUID orderId
) {
}