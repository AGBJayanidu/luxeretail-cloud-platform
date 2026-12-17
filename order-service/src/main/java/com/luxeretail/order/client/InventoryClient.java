package com.luxeretail.order.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.luxeretail.order.exception.StockUpdateUncertainException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Component
public class InventoryClient {
    private final RestClient restClient;

    public InventoryClient(@Qualifier("inventoryRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Product(BigDecimal price) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Stock(Long id, Integer quantity) {}

    private record StockUpdate(int quantity) {}

    public BigDecimal getPrice(long productId) {
        Product product = read("/api/products/{id}", productId, Product.class, "Product not found");
        if (product == null || product.price() == null || product.price().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Invalid Inventory price");
        }
        return product.price();
    }

    public Stock getStock(long productId) {
        Stock stock = read("/api/stocks/product/{id}", productId, Stock.class, "Stock not found");
        if (stock == null || stock.id() == null || stock.quantity() == null || stock.quantity() < 0) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Invalid Inventory stock");
        }
        return stock;
    }

    private <T> T read(String path, long id, Class<T> type, String missing) {
        try {
            return restClient.get().uri(path, id).retrieve().body(type);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, missing);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Inventory unavailable", ex);
        }
    }

    public void updateQuantity(long stockId, int quantity) {
        try {
            int status = restClient.put().uri("/api/stocks/{id}", stockId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new StockUpdate(quantity)).retrieve().toBodilessEntity()
                    .getStatusCode().value();
            if (status != 200 && status != 204) {
                throw new StockUpdateUncertainException(null);
            }
        } catch (HttpClientErrorException.NotFound ex) {
            // Inventory checks for the stock row before modifying it.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Stock not found");
        } catch (RestClientException ex) {
            throw new StockUpdateUncertainException(ex);
        }
    }
}
