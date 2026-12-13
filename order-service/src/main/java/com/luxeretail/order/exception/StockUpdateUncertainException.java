package com.luxeretail.order.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class StockUpdateUncertainException extends ResponseStatusException {
    public StockUpdateUncertainException(Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "Inventory stock update could not be confirmed", cause);
    }
}
