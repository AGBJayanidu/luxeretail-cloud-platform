package com.luxeretail.cart.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.luxeretail.cart.dto.CartItemRequest;
import com.luxeretail.cart.model.CartItem;
import com.luxeretail.cart.service.CartItemService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/carts")
public class CartItemController {

    private final CartItemService cartItemService;

    public CartItemController(CartItemService cartItemService) {
        this.cartItemService = cartItemService;
    }

    @GetMapping
    public List<CartItem> getAllCartItems() {
        return cartItemService.getAllCartItems();
    }

    @GetMapping("/{id}")
    public CartItem getCartItemById(@PathVariable Long id) {
        return cartItemService.getCartItemById(id);
    }

    @GetMapping("/customer/{customerId}")
    public List<CartItem> getCartItemsByCustomerId(@PathVariable Long customerId) {
        return cartItemService.getCartItemsByCustomerId(customerId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CartItem createCartItem(
            @Valid @RequestBody CartItemRequest request) {

        return cartItemService.createCartItem(toCartItem(request));
    }

    @PutMapping("/{id}")
    public CartItem updateCartItem(
            @PathVariable Long id,
            @Valid @RequestBody CartItemRequest request) {

        return cartItemService.updateCartItem(id, toCartItem(request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCartItem(@PathVariable Long id) {
        cartItemService.deleteCartItem(id);
    }

    private CartItem toCartItem(CartItemRequest request) {
        CartItem cartItem = new CartItem();
        cartItem.setCustomerId(request.customerId());
        cartItem.setProductId(request.productId());
        cartItem.setQuantity(request.quantity());
        return cartItem;
    }
}
