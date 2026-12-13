package com.luxeretail.order.client;

import com.luxeretail.order.dto.StockReservationResponse;
import com.luxeretail.order.dto.StockReleaseResponse;
import com.luxeretail.order.dto.StockUpdateRequest;
import com.luxeretail.order.exception.InventoryConflictException;
import com.luxeretail.order.exception.InventoryServiceException;
import com.luxeretail.order.exception.ProductNotFoundException;
import com.luxeretail.order.exception.StockUpdateUncertainException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(
            @Qualifier("inventoryRestClient")
            RestClient restClient) {

        this.restClient = restClient;
    }

    // Product response from Inventory Service

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProductResponse(
            BigDecimal price,
            BigDecimal unitPrice
    ) {
        public BigDecimal effectivePrice() {
            return price != null ? price : unitPrice;
        }
    }

    // Stock response from Inventory Service

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StockResponse(
            Long id,
            Long stockId,
            Integer quantity
    ) {
        public Long effectiveId() {
            return id != null ? id : stockId;
        }
    }

    // Retrieve product details

    private ProductResponse getProduct(Long productId) {

        try {

            ProductResponse product = restClient.get()
                    .uri("/api/products/{id}", productId)
                    .retrieve()
                    .body(ProductResponse.class);

            if (product == null
                    || product.effectivePrice() == null
                    || product.effectivePrice().signum() < 0) {

                throw new InventoryServiceException(
                        "Invalid product response");
            }

            return product;

        } catch (HttpClientErrorException.NotFound ex) {

            throw new ProductNotFoundException(
                    "Product not found: " + productId);

        } catch (RestClientException ex) {

            throw new InventoryServiceException(
                    "Unable to retrieve product details", ex);
        }
    }

    // Retrieve stock using the product ID

    private StockResponse getStock(Long productId) {

        try {

            StockResponse stock = restClient.get()
                    .uri("/api/stocks/product/{productId}",
                            productId)
                    .retrieve()
                    .body(StockResponse.class);

            if (stock == null
                    || stock.effectiveId() == null
                    || stock.quantity() == null
                    || stock.quantity() < 0) {

                throw new InventoryServiceException(
                        "Invalid stock response");
            }

            return stock;

        } catch (HttpClientErrorException.NotFound ex) {

            throw new ProductNotFoundException(
                    "Stock not found for product: " + productId);

        } catch (RestClientException ex) {

            throw new InventoryServiceException(
                    "Unable to retrieve stock details", ex);
        }
    }

    // Update the available stock quantity

    private void updateStock(
            Long stockId, Integer quantity) {

        try {

            StockUpdateRequest request =
                    new StockUpdateRequest(quantity);

            ResponseEntity<Void> response = restClient.put()
                    .uri("/api/stocks/{id}", stockId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();

            int status = response.getStatusCode().value();

            if (status != 200 && status != 204) {
                throw new StockUpdateUncertainException(
                        "Stock update was not confirmed", null);
            }

        } catch (RestClientException ex) {

            throw new StockUpdateUncertainException(
                    "Unable to confirm stock update", ex);
        }
    }

    // Deduct stock for a new order

    public StockReservationResponse reserveStock(
            UUID orderId,
            Long productId,
            Integer quantity) {

        ProductResponse product = getProduct(productId);

        StockResponse stock = getStock(productId);

        if (stock.quantity() < quantity) {

            throw new InventoryConflictException(
                    "Insufficient stock for product: "
                            + productId);
        }

        int remainingQuantity =
                stock.quantity() - quantity;

        updateStock(
                stock.effectiveId(),
                remainingQuantity);

        return new StockReservationResponse(
                orderId,
                productId,
                quantity,
                product.effectivePrice(),
                "RESERVED"
        );
    }

    // Restore stock when an order is cancelled

    public StockReleaseResponse releaseStock(
            UUID orderId,
            Long productId,
            Integer quantity) {

        StockResponse stock = getStock(productId);

        int restoredQuantity;

        try {
            restoredQuantity = Math.addExact(
                    stock.quantity(), quantity);
        } catch (ArithmeticException ex) {
            throw new InventoryServiceException(
                    "Stock quantity exceeds allowed range", ex);
        }

        updateStock(
                stock.effectiveId(),
                restoredQuantity);

        return new StockReleaseResponse(
                orderId,
                "RELEASED"
        );
    }
}