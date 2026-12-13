package com.luxeretail.order.exception;

public class StockUpdateUncertainException
        extends InventoryServiceException {

    public StockUpdateUncertainException(
            String message, Throwable cause) {
        super(message, cause);
    }
}