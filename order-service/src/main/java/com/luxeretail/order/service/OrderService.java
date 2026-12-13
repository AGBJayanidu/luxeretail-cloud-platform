package com.luxeretail.order.service;

import com.luxeretail.order.client.InventoryClient;
import com.luxeretail.order.dto.CreateOrderRequest;
import com.luxeretail.order.dto.OrderResponse;
import com.luxeretail.order.dto.StockReservationResponse;
import com.luxeretail.order.enums.OrderStatus;
import com.luxeretail.order.exception.InventoryConflictException;
import com.luxeretail.order.exception.InventoryServiceException;
import com.luxeretail.order.exception.InvalidOrderStateException;
import com.luxeretail.order.exception.OrderNotFoundException;
import com.luxeretail.order.exception.ProductNotFoundException;
import com.luxeretail.order.exception.StockUpdateUncertainException;
import com.luxeretail.order.model.Order;
import com.luxeretail.order.repository.OrderRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@Service
public class OrderService {

    private static final Logger logger =
            LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final InventoryClient inventoryClient;
    private final TransactionTemplate transactionTemplate;

    public OrderService(
            OrderRepository orderRepository,
            InventoryClient inventoryClient,
            PlatformTransactionManager transactionManager) {

        this.orderRepository = orderRepository;
        this.inventoryClient = inventoryClient;

        this.transactionTemplate =
                new TransactionTemplate(transactionManager);
    }

    private record StockUpdateClaim(
            Order order,
            boolean acquired
    ) {
    }

    // Create a new order

    public OrderResponse createOrder(
            CreateOrderRequest request) {

        Order order = new Order(
                request.productId(),
                request.customerName(),
                request.quantity()
        );

        Order savedOrder =
                orderRepository.saveAndFlush(order);

        return retryOrder(savedOrder.getId());
    }

    // Process or retry an existing pending order

    public synchronized OrderResponse retryOrder(UUID orderId) {

        StockUpdateClaim claim = claimStockUpdate(
                orderId, false);

        if (!claim.acquired()) {
            return OrderResponse.from(claim.order());
        }

        Order order = claim.order();

        StockReservationResponse reservation;

        try {

            reservation = inventoryClient.reserveStock(
                    order.getId(),
                    order.getProductId(),
                    order.getQuantity()
            );

        } catch (StockUpdateUncertainException ex) {

            logger.warn(
                    "Stock deduction requires verification for order {}",
                    orderId, ex);

            return getOrderById(orderId);

        } catch (InventoryConflictException |
                 ProductNotFoundException ex) {

            logger.warn(
                    "Order {} rejected: {}",
                    orderId, ex.getMessage());

            Order failedOrder = updateOrder(
                    orderId,
                    current -> {
                        current.fail();
                        current.finishStockUpdate();
                    }
            );

            return OrderResponse.from(failedOrder);

        } catch (InventoryServiceException ex) {

            logger.warn(
                    "Inventory lookup failed for order {}",
                    orderId, ex);

            Order pendingOrder = updateOrder(
                    orderId,
                    Order::finishStockUpdate
            );

            return OrderResponse.from(pendingOrder);
        }

        Order confirmedOrder = updateOrder(
                orderId,
                current -> {
                    current.confirm(reservation.unitPrice());
                    current.finishStockUpdate();
                }
        );

        logger.info("Order {} confirmed", orderId);

        return OrderResponse.from(confirmedOrder);
    }

    // Retrieve all orders

    public List<OrderResponse> getAllOrders() {

        return orderRepository.findAll()
                .stream()
                .map(OrderResponse::from)
                .toList();
    }

    // Retrieve a specific order

    public OrderResponse getOrderById(UUID orderId) {

        return OrderResponse.from(findOrder(orderId));
    }

    // Cancel an order

    public synchronized OrderResponse cancelOrder(UUID orderId) {

        StockUpdateClaim claim = claimStockUpdate(
                orderId, true);

        if (!claim.acquired()) {
            return OrderResponse.from(claim.order());
        }

        Order order = claim.order();

        try {

            inventoryClient.releaseStock(
                    order.getId(),
                    order.getProductId(),
                    order.getQuantity()
            );

        } catch (StockUpdateUncertainException ex) {

            logger.warn(
                    "Stock restoration requires verification for order {}",
                    orderId, ex);

            return getOrderById(orderId);

        } catch (InventoryServiceException |
                 ProductNotFoundException ex) {

            logger.warn(
                    "Unable to retrieve stock for cancellation {}",
                    orderId, ex);

            Order pendingCancellation = updateOrder(
                    orderId,
                    Order::finishStockUpdate
            );

            return OrderResponse.from(pendingCancellation);
        }

        Order cancelledOrder = updateOrder(
                orderId,
                current -> {
                    current.cancel();
                    current.finishStockUpdate();
                }
        );

        logger.info("Order {} cancelled", orderId);

        return OrderResponse.from(cancelledOrder);
    }

    // Claim an order before contacting Inventory Service

    private StockUpdateClaim claimStockUpdate(
            UUID orderId,
            boolean cancellation) {

        return transactionTemplate.execute(transaction -> {

            Order order = orderRepository
                    .findByIdForUpdate(orderId)
                    .orElseThrow(() ->
                            new OrderNotFoundException(
                                    "Order not found: " + orderId));

            if (cancellation) {

                if (order.getStatus() == OrderStatus.CANCELLED) {
                    return new StockUpdateClaim(order, false);
                }

                if (order.getStatus() != OrderStatus.CONFIRMED
                        && order.getStatus()
                        != OrderStatus.CANCEL_PENDING) {

                    throw new InvalidOrderStateException(
                            "Order cannot be cancelled in "
                                    + order.getStatus()
                                    + " status");
                }

            } else if (order.getStatus() != OrderStatus.PENDING) {

                return new StockUpdateClaim(order, false);
            }

            if (order.isStockUpdateUnresolved()) {
                return new StockUpdateClaim(order, false);
            }

            if (cancellation
                    && order.getStatus() == OrderStatus.CONFIRMED) {

                order.requestCancellation();
            }

            order.beginStockUpdate();

            Order savedOrder =
                    orderRepository.saveAndFlush(order);

            return new StockUpdateClaim(savedOrder, true);
        });
    }

    // Find an existing order

    private Order findOrder(UUID orderId) {

        return orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found: " + orderId));
    }

    // Execute a short database transaction

    private Order updateOrder(
            UUID orderId,
            Consumer<Order> action) {

        return transactionTemplate.execute(transaction -> {

            Order order = orderRepository
                    .findByIdForUpdate(orderId)
                    .orElseThrow(() ->
                            new OrderNotFoundException(
                                    "Order not found: " + orderId));

            action.accept(order);

            return orderRepository.saveAndFlush(order);
        });
    }
}