package com.luxeretail.cart.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.luxeretail.cart.service.CartItemService;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CartItemControllerTest {

    @Mock
    private CartItemService cartItemService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new CartItemController(cartItemService))
                .build();
    }

    @Test
    void createCartItem() throws Exception {
        mockMvc.perform(post("/api/carts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "id": 999,
                        "customerId": 10,
                        "productId": 5,
                        "quantity": 2
                    }
                    """))
                .andExpect(status().isCreated());

        verify(cartItemService).createCartItem(argThat(cartItem ->
                cartItem.getId() == null
                && Long.valueOf(10L).equals(cartItem.getCustomerId())
                && Long.valueOf(5L).equals(cartItem.getProductId())
                && Integer.valueOf(2).equals(cartItem.getQuantity())));
    }

    @Test
    void updateCartItem() throws Exception {
        mockMvc.perform(put("/api/carts/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "customerId": 10,
                        "productId": 5,
                        "quantity": 4
                    }
                    """))
                .andExpect(status().isOk());

        verify(cartItemService).updateCartItem(
                eq(1L),
                argThat(cartItem ->
                        cartItem.getId() == null
                        && Integer.valueOf(4).equals(cartItem.getQuantity())));
    }

    @Test
    void rejectCartItemWithZeroQuantity() throws Exception {
        mockMvc.perform(post("/api/carts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "customerId": 10,
                        "productId": 5,
                        "quantity": 0
                    }
                    """))
                .andExpect(status().isBadRequest());
    }
}
