package com.luxeretail.cart.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.luxeretail.cart.model.CartItem;
import com.luxeretail.cart.repository.CartItemRepository;

@Service
public class CartItemService {

    private final CartItemRepository cartItemRepository;

    public CartItemService(CartItemRepository cartItemRepository) {
        this.cartItemRepository = cartItemRepository;
    }

    public List<CartItem> getAllCartItems() {
        return cartItemRepository.findAll();
    }

    public CartItem getCartItemById(Long id) {
        return cartItemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
    }

    public List<CartItem> getCartItemsByCustomerId(Long customerId) {
        return cartItemRepository.findByCustomerId(customerId);
    }

    @Transactional
    public CartItem createCartItem(CartItem cartItem) {
        if (cartItemRepository.existsByCustomerIdAndProductId(
                cartItem.getCustomerId(), cartItem.getProductId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item already exists in cart");
        }
        cartItem.setId(null);
        return cartItemRepository.save(cartItem);
    }

    @Transactional
    public CartItem updateCartItem(Long id, CartItem request) {
        CartItem cartItem = getCartItemById(id);

        boolean itemChanged = !cartItem.getCustomerId().equals(request.getCustomerId())
                || !cartItem.getProductId().equals(request.getProductId());
        if (itemChanged && cartItemRepository.existsByCustomerIdAndProductId(
                request.getCustomerId(), request.getProductId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item already exists in cart");
        }

        cartItem.setCustomerId(request.getCustomerId());
        cartItem.setProductId(request.getProductId());
        cartItem.setQuantity(request.getQuantity());

        return cartItemRepository.save(cartItem);
    }

    @Transactional
    public void deleteCartItem(Long id) {
        if (!cartItemRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found");
        }
        cartItemRepository.deleteById(id);
    }
}
