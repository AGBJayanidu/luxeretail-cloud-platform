package com.luxeretail.cart.service;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.luxeretail.cart.model.CartItem;
import com.luxeretail.cart.repository.CartItemRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartItemServiceTest {

    @Mock
    private CartItemRepository cartItemRepository;

    private CartItemService cartItemService;
    private CartItem cartItem;

    @BeforeEach
    void setUp() {
        cartItemService = new CartItemService(cartItemRepository);

        cartItem = new CartItem();
        cartItem.setCustomerId(10L);
        cartItem.setProductId(5L);
        cartItem.setQuantity(2);
    }

    @Test
    void createCartItemSavesItem() {
        when(cartItemRepository.existsByCustomerIdAndProductId(10L, 5L)).thenReturn(false);
        when(cartItemRepository.save(any(CartItem.class))).thenAnswer(invocation -> {
            CartItem saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        CartItem result = cartItemService.createCartItem(cartItem);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getQuantity()).isEqualTo(2);
        verify(cartItemRepository).save(cartItem);
    }

    @Test
    void createCartItemRejectsDuplicateProductForCustomer() {
        when(cartItemRepository.existsByCustomerIdAndProductId(10L, 5L)).thenReturn(true);

        assertThatThrownBy(() -> cartItemService.createCartItem(cartItem))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(cartItemRepository, never()).save(any(CartItem.class));
    }

    @Test
    void getCartItemByIdThrowsWhenItemDoesNotExist() {
        when(cartItemRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartItemService.getCartItemById(99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void updateCartItemChangesQuantity() {
        CartItem existing = new CartItem();
        existing.setId(1L);
        existing.setCustomerId(10L);
        existing.setProductId(5L);
        existing.setQuantity(2);

        CartItem request = new CartItem();
        request.setCustomerId(10L);
        request.setProductId(5L);
        request.setQuantity(4);

        when(cartItemRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(cartItemRepository.save(existing)).thenReturn(existing);

        CartItem result = cartItemService.updateCartItem(1L, request);

        assertThat(result.getQuantity()).isEqualTo(4);
        verify(cartItemRepository).save(existing);
    }

    @Test
    void updateCartItemRejectsDuplicateProductWhenMovingItem() {
        CartItem existing = new CartItem();
        existing.setId(1L);
        existing.setCustomerId(10L);
        existing.setProductId(5L);
        existing.setQuantity(2);

        CartItem request = new CartItem();
        request.setCustomerId(10L);
        request.setProductId(8L);
        request.setQuantity(2);

        when(cartItemRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(cartItemRepository.existsByCustomerIdAndProductId(10L, 8L)).thenReturn(true);

        assertThatThrownBy(() -> cartItemService.updateCartItem(1L, request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(cartItemRepository, never()).save(any(CartItem.class));
    }

    @Test
    void getCartItemsByCustomerIdReturnsRepositoryResult() {
        when(cartItemRepository.findByCustomerId(10L)).thenReturn(List.of(cartItem));

        assertThat(cartItemService.getCartItemsByCustomerId(10L)).hasSize(1);
    }
}
