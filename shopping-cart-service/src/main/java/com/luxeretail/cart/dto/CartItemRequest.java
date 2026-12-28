package com.luxeretail.cart.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CartItemRequest(

        @NotNull
        @Positive
        Long customerId,

        @NotNull
        @Positive
        Long productId,

        @NotNull
        @Positive
        Integer quantity

) {
}
