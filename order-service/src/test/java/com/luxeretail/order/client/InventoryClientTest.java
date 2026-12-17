package com.luxeretail.order.client;

import com.luxeretail.order.exception.StockUpdateUncertainException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class InventoryClientTest {
    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://inventory");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final InventoryClient client = new InventoryClient(builder.build());

    @Test
    void readsInventoryFieldsAndSendsAbsoluteQuantity() {
        server.expect(requestTo("http://inventory/api/products/1"))
                .andRespond(withSuccess("{\"price\":12.50,\"name\":\"Example\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://inventory/api/stocks/product/1"))
                .andRespond(withSuccess("{\"id\":7,\"productId\":1,\"quantity\":50}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://inventory/api/stocks/7"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("{\"quantity\":45}"))
                .andRespond(withSuccess());

        assertEquals(0, new BigDecimal("12.50").compareTo(client.getPrice(1)));
        assertEquals(new InventoryClient.Stock(7L, 50), client.getStock(1));
        client.updateQuantity(7, 45);
        server.verify();
    }

    @Test
    void missingStockIsADefiniteRejection() {
        server.expect(requestTo("http://inventory/api/stocks/7"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        var error = assertThrows(ResponseStatusException.class, () -> client.updateQuantity(7, 50));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        server.verify();
    }

    @Test
    void serverErrorDuringStockWriteHasUncertainOutcome() {
        server.expect(requestTo("http://inventory/api/stocks/7")).andRespond(withServerError());
        var error = assertThrows(StockUpdateUncertainException.class, () -> client.updateQuantity(7, 50));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        server.verify();
    }
}
