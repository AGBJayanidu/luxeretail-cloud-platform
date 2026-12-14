
package com.luxeretail.inventory.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.luxeretail.inventory.model.Product;
import com.luxeretail.inventory.model.Stock;
import com.luxeretail.inventory.service.ProductService;
import com.luxeretail.inventory.service.StockService;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class InventoryControllerTest {

    @Mock
    private ProductService productService;

    @Mock
    private StockService stockService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new ProductController(productService),
                new StockController(stockService))
                .build();
    }

    @Test
    void createProduct() throws Exception {
        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "id": 999,
                        "sku": "PHONE-001",
                        "name": "Samsung Galaxy A56",
                        "category": "Smartphones",
                        "price": 125000.00
                    }
                    """))
                .andExpect(status().isCreated());

        verify(productService).createProduct(argThat(product ->
                product.getId() == null
                && "PHONE-001".equals(product.getSku())
                && "Samsung Galaxy A56".equals(product.getName())));
    }

    @Test
    void updateProduct() throws Exception {
        mockMvc.perform(put("/api/products/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "id": 999,
                        "sku": "PHONE-001",
                        "name": "Updated Phone",
                        "category": "Smartphones",
                        "price": 120000.00
                    }
                    """))
                .andExpect(status().isOk());

        verify(productService).updateProduct(
                eq(1L),
                argThat(product ->
                        product.getId() == null
                        && "Updated Phone".equals(product.getName())));
    }

    @Test
    void createStock() throws Exception {
        mockMvc.perform(post("/api/stocks")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "id": 999,
                        "productId": 1,
                        "quantity": 50
                    }
                    """))
                .andExpect(status().isCreated());

        verify(stockService).createStock(argThat(stock ->
                stock.getId() == null
                && Long.valueOf(1L).equals(stock.getProductId())
                && Integer.valueOf(50).equals(stock.getQuantity())));
    }

    @Test
    void updateStock() throws Exception {
        mockMvc.perform(put("/api/stocks/10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "quantity": 45
                    }
                    """))
                .andExpect(status().isOk());

        verify(stockService).updateStock(
                eq(10L),
                argThat(stock ->
                        stock.getId() == null
                        && stock.getProductId() == null
                        && Integer.valueOf(45).equals(stock.getQuantity())));
    }
}
