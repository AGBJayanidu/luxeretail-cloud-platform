package com.luxeretail.customer.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.luxeretail.customer.service.CustomerService;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CustomerControllerTest {

    @Mock
    private CustomerService customerService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new CustomerController(customerService))
                .build();
    }

    @Test
    void createCustomer() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "id": 999,
                        "name": "Jane Doe",
                        "email": "jane@example.com",
                        "phone": "0771234567",
                        "address": "123 Main Street"
                    }
                    """))
                .andExpect(status().isCreated());

        verify(customerService).createCustomer(argThat(customer ->
                customer.getId() == null
                && "Jane Doe".equals(customer.getName())
                && "jane@example.com".equals(customer.getEmail())));
    }

    @Test
    void updateCustomer() throws Exception {
        mockMvc.perform(put("/api/customers/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "id": 999,
                        "name": "Jane Smith",
                        "email": "jane.smith@example.com",
                        "phone": "0771234567",
                        "address": "456 Side Street"
                    }
                    """))
                .andExpect(status().isOk());

        verify(customerService).updateCustomer(
                eq(1L),
                argThat(customer ->
                        customer.getId() == null
                        && "Jane Smith".equals(customer.getName())
                        && "jane.smith@example.com".equals(customer.getEmail())));
    }

    @Test
    void rejectCustomerWithInvalidEmail() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Jane Doe",
                        "email": "not-an-email"
                    }
                    """))
                .andExpect(status().isBadRequest());
    }
}
