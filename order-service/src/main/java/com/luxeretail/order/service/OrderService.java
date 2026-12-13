package com.luxeretail.order.service;

import com.luxeretail.order.client.InventoryClient;
import com.luxeretail.order.client.InventoryClient.Stock;
import com.luxeretail.order.dto.CreateOrderRequest;
import com.luxeretail.order.dto.OrderResponse;
import com.luxeretail.order.enums.OrderStatus;
import com.luxeretail.order.exception.StockUpdateUncertainException;
import com.luxeretail.order.model.Order;
import com.luxeretail.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final InventoryClient inventory;
    private final TransactionTemplate transaction;

    public OrderService(OrderRepository orders, InventoryClient inventory, TransactionTemplate transaction) {
        this.orders = orders;
        this.inventory = inventory;
        this.transaction = transaction;
    }

    public OrderResponse createOrder(CreateOrderRequest request) {
        BigDecimal price = inventory.getPrice(request.productId());
        Stock stock = inventory.getStock(request.productId());
        if (stock.quantity() < request.quantity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock");
        }
        Order order = new Order(request.productId(), request.customerName(), request.quantity(), price);
        if (order.getTotalPrice().precision() - order.getTotalPrice().scale() > 17) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order total exceeds the supported amount");
        }
        inventory.updateQuantity(stock.id(), stock.quantity() - request.quantity());
        return OrderResponse.from(orders.saveAndFlush(order));
    }

    public List<OrderResponse> getAllOrders() {
        return orders.findAll().stream().map(OrderResponse::from).toList();
    }

    public OrderResponse getOrderById(UUID id) {
        return OrderResponse.from(orders.findById(id).orElseThrow(OrderService::orderNotFound));
    }

    public OrderResponse cancelOrder(UUID id) {
        Order order = transaction.execute(tx -> {
            Order current = lockedOrder(id);
            if (current.getStatus() == OrderStatus.CONFIRMED) {
                if (current.isCancellationClaimed()) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Cancellation already claimed");
                }
                current.claimCancellation();
            }
            return current;
        });
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return OrderResponse.from(order);
        }

        try {
            Stock stock = inventory.getStock(order.getProductId());
            long restored = (long) stock.quantity() + order.getQuantity();
            if (restored > Integer.MAX_VALUE) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Restored stock exceeds the supported quantity");
            }
            inventory.updateQuantity(stock.id(), (int) restored);
        } catch (StockUpdateUncertainException ex) {
            // Inventory may have applied the restoration. Keep the committed claim.
            throw ex;
        } catch (ResponseStatusException ex) {
            transaction.executeWithoutResult(tx -> lockedOrder(id).clearCancellationClaim());
            throw ex;
        }

        Order cancelled = transaction.execute(tx -> {
            Order current = lockedOrder(id);
            current.cancel();
            return current;
        });
        return OrderResponse.from(cancelled);
    }

    private Order lockedOrder(UUID id) {
        return orders.findByIdForUpdate(id).orElseThrow(OrderService::orderNotFound);
    }

    private static ResponseStatusException orderNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
    }
}
