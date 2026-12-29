
package com.luxeretail.inventory.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

@JsonIgnoreProperties(ignoreUnknown = true)
public record StockRequest(

        Long productId,

        @NotNull
        @PositiveOrZero
        Integer quantity

) {
}
