package com.luxeretail.order.service;

import com.luxeretail.order.client.InventoryClient;
import com.luxeretail.order.client.InventoryClient.Stock;
import com.luxeretail.order.dto.CreateOrderRequest;
import com.luxeretail.order.dto.OrderResponse;
import com.luxeretail.order.enums.OrderStatus;
import com.luxeretail.order.exception.StockUpdateUncertainException;
import com.luxeretail.order.model.Order;
import com.luxeretail.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:order_test_db",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.h2.console.enabled=false"
})
class OrderServiceTest {
    @Autowired private OrderService service;
    @Autowired private OrderRepository orders;
    @Autowired private TransactionTemplate transaction;
    @MockitoBean private InventoryClient inventory;

    private final CreateOrderRequest request = new CreateOrderRequest(1L, "Test Customer", 2);
    private final BigDecimal price = new BigDecimal("7500.00");

    @BeforeEach
    void setUp() {
        orders.deleteAll();
        when(inventory.getPrice(1L)).thenReturn(price);
        when(inventory.getStock(1L)).thenReturn(new Stock(7L, 50));
    }

    @Test
    void createsConfirmedOrderWithInventoryPrice() {
        OrderResponse created = service.createOrder(request);

        verify(inventory).updateQuantity(7L, 48);
        assertEquals(OrderStatus.CONFIRMED, created.status());
        assertEquals(price, created.unitPrice());
        assertEquals(new BigDecimal("15000.00"), created.totalPrice());
        assertEquals(created.id(), service.getOrderById(created.id()).id());
        assertEquals(created.id(), service.getAllOrders().getFirst().id());
    }

    @Test
    void rejectsInsufficientStockBeforeWriting() {
        when(inventory.getStock(1L)).thenReturn(new Stock(7L, 1));
        assertCreateFailure(HttpStatus.CONFLICT);
        verify(inventory, never()).updateQuantity(anyLong(), anyInt());
    }

    @Test
    void rejectsMissingProduct() {
        when(inventory.getPrice(1L)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        assertCreateFailure(HttpStatus.NOT_FOUND);
        verify(inventory, never()).getStock(anyLong());
    }

    @Test
    void unavailableInventoryDoesNotCreateOrder() {
        when(inventory.getStock(1L)).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        assertCreateFailure(HttpStatus.SERVICE_UNAVAILABLE);
        verify(inventory, never()).updateQuantity(anyLong(), anyInt());
    }

    @Test
    void uncertainDeductionIsSentOnce() {
        doThrow(new StockUpdateUncertainException(null)).when(inventory).updateQuantity(7L, 48);
        assertCreateFailure(HttpStatus.SERVICE_UNAVAILABLE);
        verify(inventory).updateQuantity(7L, 48);
    }

    @Test
    void missingOrderReturnsNotFound() {
        UUID id = UUID.randomUUID();
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.getOrderById(id)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.cancelOrder(id)).getStatusCode());
    }

    @Test
    void repeatedCancellationRestoresStockOnce() {
        UUID id = confirmedOrder();
        assertEquals(OrderStatus.CANCELLED, service.cancelOrder(id).status());
        assertEquals(OrderStatus.CANCELLED, service.cancelOrder(id).status());
        verify(inventory).updateQuantity(7L, 52);
        assertFalse(orders.findById(id).orElseThrow().isCancellationClaimed());
    }

    @Test
    void failedStockLookupReleasesClaim() {
        UUID id = confirmedOrder();
        when(inventory.getStock(1L))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenReturn(new Stock(7L, 50));
        assertThrows(ResponseStatusException.class, () -> service.cancelOrder(id));
        assertEquals(OrderStatus.CANCELLED, service.cancelOrder(id).status());
        verify(inventory).updateQuantity(7L, 52);
    }

    @Test
    void lostRestorationResponseKeepsClaim() {
        UUID id = confirmedOrder();
        doThrow(new StockUpdateUncertainException(null)).when(inventory).updateQuantity(7L, 52);
        assertThrows(StockUpdateUncertainException.class, () -> service.cancelOrder(id));
        assertCancellationBlocked(id);
        verify(inventory).updateQuantity(7L, 52);
    }

    @Test
    void databaseFailureAfterRestorationKeepsClaim() {
        UUID id = confirmedOrder();
        OrderRepository failingRepository = mock(OrderRepository.class);
        when(failingRepository.findByIdForUpdate(id))
                .thenAnswer(call -> orders.findByIdForUpdate(id))
                .thenThrow(new DataAccessResourceFailureException("Simulated database failure"));
        OrderService interruptedService = new OrderService(failingRepository, inventory, transaction);

        assertThrows(DataAccessResourceFailureException.class, () -> interruptedService.cancelOrder(id));
        assertCancellationBlocked(id);
        verify(inventory).updateQuantity(7L, 52);
    }

    @Test
    void concurrentCancellationSeesCommittedClaim() throws Exception {
        UUID id = confirmedOrder();
        CountDownLatch writing = new CountDownLatch(1);
        CountDownLatch completeWrite = new CountDownLatch(1);
        doAnswer(call -> {
            writing.countDown();
            assertTrue(completeWrite.await(10, TimeUnit.SECONDS));
            return null;
        }).when(inventory).updateQuantity(7L, 52);

        try (var executor = Executors.newSingleThreadExecutor()) {
            var first = executor.submit(() -> service.cancelOrder(id));
            try {
                assertTrue(writing.await(10, TimeUnit.SECONDS));
                assertCancellationBlocked(id);
            } finally {
                completeWrite.countDown();
            }
            assertEquals(OrderStatus.CANCELLED, first.get(10, TimeUnit.SECONDS).status());
        }
        verify(inventory).updateQuantity(7L, 52);
    }

    private UUID confirmedOrder() {
        return orders.saveAndFlush(new Order(1L, "Test Customer", 2, price)).getId();
    }

    private void assertCreateFailure(HttpStatus expected) {
        assertEquals(expected, assertThrows(ResponseStatusException.class,
                () -> service.createOrder(request)).getStatusCode());
        assertEquals(0, orders.count());
    }

    private void assertCancellationBlocked(UUID id) {
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.cancelOrder(id)).getStatusCode());
        Order stored = orders.findById(id).orElseThrow();
        assertEquals(OrderStatus.CONFIRMED, stored.getStatus());
        assertTrue(stored.isCancellationClaimed());
    }

    @Test
    void rejectsOrderTotalExceedingSupportedAmount() {
        when(inventory.getPrice(1L))
                .thenReturn(new BigDecimal("99999999.99"));

        when(inventory.getStock(1L))
                .thenReturn(new Stock(7L, 2_000_000_000));

        CreateOrderRequest largeOrder = new CreateOrderRequest(
                1L, "Test Customer", 2_000_000_000);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.createOrder(largeOrder));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(0, orders.count());

        verify(inventory, never())
                .updateQuantity(anyLong(), anyInt());
    }

    @Test
    void rejectsStockRestorationOverflow() {
        UUID id = confirmedOrder();

        when(inventory.getStock(1L))
                .thenReturn(new Stock(7L, Integer.MAX_VALUE));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.cancelOrder(id));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());

        Order stored = orders.findById(id).orElseThrow();

        assertEquals(OrderStatus.CONFIRMED, stored.getStatus());
        assertFalse(stored.isCancellationClaimed());

        verify(inventory, never())
                .updateQuantity(anyLong(), anyInt());
    }
}
