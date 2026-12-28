package com.luxeretail.cart.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.luxeretail.cart.model.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByCustomerId(Long customerId);

    boolean existsByCustomerIdAndProductId(Long customerId, Long productId);
}
