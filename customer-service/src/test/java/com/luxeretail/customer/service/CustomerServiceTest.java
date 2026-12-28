package com.luxeretail.customer.service;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.luxeretail.customer.model.Customer;
import com.luxeretail.customer.repository.CustomerRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    private CustomerService customerService;
    private Customer customer;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository);

        customer = new Customer();
        customer.setName("Jane Doe");
        customer.setEmail("jane@example.com");
        customer.setPhone("0771234567");
        customer.setAddress("123 Main Street");
    }

    @Test
    void createCustomerSavesCustomer() {
        when(customerRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        Customer result = customerService.createCustomer(customer);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getEmail()).isEqualTo("jane@example.com");
        verify(customerRepository).save(customer);
    }

    @Test
    void createCustomerRejectsDuplicateEmail() {
        when(customerRepository.existsByEmail("jane@example.com")).thenReturn(true);

        assertThatThrownBy(() -> customerService.createCustomer(customer))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    void getCustomerByIdThrowsWhenCustomerDoesNotExist() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.getCustomerById(99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void updateCustomerChangesAllFields() {
        Customer existing = new Customer();
        existing.setId(1L);
        existing.setName("Old name");
        existing.setEmail("old@example.com");
        existing.setPhone("0700000000");
        existing.setAddress("Old address");

        Customer request = new Customer();
        request.setName("New name");
        request.setEmail("new@example.com");
        request.setPhone("0711111111");
        request.setAddress("New address");

        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(customerRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(customerRepository.save(existing)).thenReturn(existing);

        Customer result = customerService.updateCustomer(1L, request);

        assertThat(result.getName()).isEqualTo("New name");
        assertThat(result.getEmail()).isEqualTo("new@example.com");
        assertThat(result.getPhone()).isEqualTo("0711111111");
        assertThat(result.getAddress()).isEqualTo("New address");
    }

    @Test
    void updateCustomerRejectsDuplicateEmail() {
        Customer existing = new Customer();
        existing.setId(1L);
        existing.setEmail("old@example.com");

        Customer request = new Customer();
        request.setName("New name");
        request.setEmail("taken@example.com");

        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(customerRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> customerService.updateCustomer(1L, request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    void getAllCustomersReturnsRepositoryResult() {
        when(customerRepository.findAll()).thenReturn(List.of(customer));

        assertThat(customerService.getAllCustomers()).hasSize(1);
    }
}
