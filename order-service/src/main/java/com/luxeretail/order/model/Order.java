package com.luxeretail.order.model;

import com.luxeretail.order.enums.OrderStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity(name = "CustomerOrder")
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private Long productId;

    @Column(nullable = false, length = 100)
    private String customerName;

    @Column(nullable = false)
    private Integer quantity;

    @Column(precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(precision = 19, scale = 2)
    private BigDecimal totalPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Column(name = "stock_update_unresolved")
    private Boolean stockUpdateUnresolved = false;

    @Version
    private Long version;

    protected Order() {
    }

    public Order(Long productId, String customerName,
                 Integer quantity) {

        this.productId = productId;
        this.customerName = customerName;
        this.quantity = quantity;
        this.status = OrderStatus.PENDING;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void confirm(BigDecimal unitPrice) {

        if (this.status != OrderStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending orders can be confirmed");
        }

        if (unitPrice == null || unitPrice.signum() < 0) {
            throw new IllegalArgumentException(
                    "Invalid unit price");
        }

        this.unitPrice = unitPrice;
        this.totalPrice = unitPrice.multiply(
                BigDecimal.valueOf(this.quantity));

        this.status = OrderStatus.CONFIRMED;
    }

    public void fail() {

        if (this.status != OrderStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending orders can be marked as failed");
        }

        this.status = OrderStatus.FAILED;
    }

    public void requestCancellation() {

    if (this.status != OrderStatus.CONFIRMED) {
        throw new IllegalStateException(
                "Only confirmed orders can be cancelled");
    }

    this.status = OrderStatus.CANCEL_PENDING;
}

public void cancel() {

    if (this.status != OrderStatus.CANCEL_PENDING) {
        throw new IllegalStateException(
                "Cancellation has not been requested");
    }

    this.status = OrderStatus.CANCELLED;
}

    public UUID getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public boolean isStockUpdateUnresolved() {
    return Boolean.TRUE.equals(stockUpdateUnresolved);
}

public void beginStockUpdate() {
    this.stockUpdateUnresolved = true;
}

public void finishStockUpdate() {
    this.stockUpdateUnresolved = false;
}
}