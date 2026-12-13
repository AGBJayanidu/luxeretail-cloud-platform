package com.luxeretail.order.service;

import com.luxeretail.order.client.InventoryClient;
import com.luxeretail.order.dto.CreateOrderRequest;
import com.luxeretail.order.dto.OrderResponse;
import com.luxeretail.order.dto.StockReservationResponse;
import com.luxeretail.order.dto.StockReleaseResponse;
import com.luxeretail.order.enums.OrderStatus;
import com.luxeretail.order.exception.InventoryServiceException;
import com.luxeretail.order.repository.OrderRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:order_test_db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.h2.console.enabled=false"
})
class OrderServiceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @MockitoBean
    private InventoryClient inventoryClient;

    private CreateOrderRequest request;

    @BeforeEach
    void setUp() {

        orderRepository.deleteAll();

        request = new CreateOrderRequest(
                1L,
                "Test Customer",
                2
        );
    }

    // Test 1: Successful order creation

    @Test
    void shouldCreateAndSaveConfirmedOrder() {

        mockSuccessfulReservation();

        OrderResponse response =
                orderService.createOrder(request);

        assertNotNull(response.id());

        assertEquals(
                OrderStatus.CONFIRMED,
                response.status());

        assertEquals(
                new BigDecimal("15000.00"),
                response.totalPrice());

        assertEquals(1L, orderRepository.count());

        assertEquals(
                OrderStatus.CONFIRMED,
                orderRepository.findById(response.id())
                        .orElseThrow()
                        .getStatus());

        verify(inventoryClient).reserveStock(
                response.id(), 1L, 2);
    }

    // Test 2: Inventory failure and retry

    @Test
    void shouldRecoverFromInventoryFailure() {

        when(inventoryClient.reserveStock(
                any(UUID.class), eq(1L), eq(2)))
                .thenThrow(new InventoryServiceException(
                        "Inventory unavailable"));

        OrderResponse pending =
                orderService.createOrder(request);

        assertEquals(
                OrderStatus.PENDING,
                pending.status());

        assertEquals(1L, orderRepository.count());

        mockSuccessfulReservation();

        OrderResponse confirmed =
                orderService.retryOrder(pending.id());

        assertEquals(
                pending.id(),
                confirmed.id());

        assertEquals(
                OrderStatus.CONFIRMED,
                confirmed.status());

        assertEquals(1L, orderRepository.count());

        verify(inventoryClient, times(2))
                .reserveStock(pending.id(), 1L, 2);
    }

    // Test 3: Successful order cancellation

    @Test
    void shouldCancelConfirmedOrder() {

        mockSuccessfulReservation();

        OrderResponse confirmed =
                orderService.createOrder(request);

        when(inventoryClient.releaseStock(
        confirmed.id(), 1L, 2))
                .thenReturn(new StockReleaseResponse(
                        confirmed.id(),
                        "RELEASED"
                ));

        OrderResponse cancelled =
                orderService.cancelOrder(confirmed.id());

        assertEquals(
                OrderStatus.CANCELLED,
                cancelled.status());

        assertEquals(
                OrderStatus.CANCELLED,
                orderRepository.findById(confirmed.id())
                        .orElseThrow()
                        .getStatus());

        // Repeating cancellation must not release stock again

        orderService.cancelOrder(confirmed.id());

        verify(inventoryClient, times(1))
        .releaseStock(confirmed.id(), 1L, 2);
    }

    @Test
void shouldNotRepeatUncertainStockUpdate() {

    when(inventoryClient.reserveStock(
            any(UUID.class), eq(1L), eq(2)))
            .thenThrow(
                    new com.luxeretail.order.exception
                            .StockUpdateUncertainException(
                                    "Stock update timeout", null));

    OrderResponse pending =
            orderService.createOrder(request);

    assertEquals(
            OrderStatus.PENDING,
            pending.status());

    assertTrue(pending.stockUpdateUnresolved());

    OrderResponse retried =
            orderService.retryOrder(pending.id());

    assertTrue(retried.stockUpdateUnresolved());

    assertEquals(1L, orderRepository.count());

    verify(inventoryClient, times(1))
            .reserveStock(pending.id(), 1L, 2);
}
    // Simulate a successful Inventory Service response

    private void mockSuccessfulReservation() {

        doAnswer(invocation -> {

            UUID orderId = invocation.getArgument(0);
            Long productId = invocation.getArgument(1);
            Integer quantity = invocation.getArgument(2);

            return new StockReservationResponse(
                    orderId,
                    productId,
                    quantity,
                    new BigDecimal("7500.00"),
                    "RESERVED"
            );

        }).when(inventoryClient).reserveStock(
                any(UUID.class),
                anyLong(),
                anyInt()
        );
    }
}