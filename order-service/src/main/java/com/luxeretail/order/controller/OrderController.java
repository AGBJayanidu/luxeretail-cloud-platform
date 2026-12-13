package com.luxeretail.order.controller;

import com.luxeretail.order.dto.CreateOrderRequest;
import com.luxeretail.order.dto.OrderResponse;
import com.luxeretail.order.enums.OrderStatus;
import com.luxeretail.order.service.OrderService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // Create a new order

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request) {

        OrderResponse order =
                orderService.createOrder(request);

        HttpStatus status = switch (order.status()) {

            case CONFIRMED -> HttpStatus.CREATED;

            case PENDING -> HttpStatus.ACCEPTED;

            default -> HttpStatus.CONFLICT;
        };

        return ResponseEntity.status(status)
                .location(URI.create(
                        "/api/orders/" + order.id()))
                .body(order);
    }

    // Retrieve all orders

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getAllOrders() {

        return ResponseEntity.ok(
                orderService.getAllOrders());
    }

    // Retrieve an order by ID

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable("id") UUID id) {

        return ResponseEntity.ok(
                orderService.getOrderById(id));
    }

    // Retry a pending order

    @PostMapping("/{id}/retry")
    public ResponseEntity<OrderResponse> retryOrder(
            @PathVariable("id") UUID id) {

        OrderResponse order =
                orderService.retryOrder(id);

        HttpStatus status = switch (order.status()) {

            case CONFIRMED -> HttpStatus.OK;

            case PENDING -> HttpStatus.ACCEPTED;

            default -> HttpStatus.CONFLICT;
        };

        return ResponseEntity.status(status)
                .body(order);
    }

    // Cancel an order or retry cancellation

    @PostMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable("id") UUID id) {

        OrderResponse order =
                orderService.cancelOrder(id);

        if (order.status() == OrderStatus.CANCEL_PENDING) {

            return ResponseEntity.accepted()
                    .body(order);
        }

        return ResponseEntity.ok(order);
    }
}