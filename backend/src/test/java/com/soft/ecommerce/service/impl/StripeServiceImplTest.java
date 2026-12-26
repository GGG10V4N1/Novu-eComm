package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.model.Address;
import com.soft.ecommerce.payload.StripePaymentDTO;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.CustomerSearchResult;
import com.stripe.model.PaymentIntent;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.CustomerSearchParams;
import com.stripe.param.PaymentIntentCreateParams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StripeServiceImplTest {

    @InjectMocks
    private StripeServiceImpl stripeService;

    private StripePaymentDTO buildPaymentDto() {
        Address address = Address.builder()
                .street("Av. Larco 745")
                .city("Lima")
                .state("Lima")
                .country("PE")
                .pincode("15074")
                .build();
        StripePaymentDTO dto = new StripePaymentDTO();
        dto.setAmount(15000L);
        dto.setCurrency("usd");
        dto.setEmail("carlos.mendoza@demo.pe");
        dto.setName("carlos_mendoza");
        dto.setAddress(address);
        dto.setDescription("Novu Demo Order");
        return dto;
    }

    @Test
    void paymentIntent_whenCustomerNotFound_shouldCreateCustomerAndPaymentIntent() throws StripeException {
        CustomerSearchResult emptySearch = mock(CustomerSearchResult.class);
        Customer createdCustomer = mock(Customer.class);
        PaymentIntent expectedIntent = mock(PaymentIntent.class);

        when(emptySearch.getData()).thenReturn(List.of());
        when(createdCustomer.getId()).thenReturn("cus_new_123");
        when(expectedIntent.getId()).thenReturn("pi_new_123");

        try (MockedStatic<Customer> customerStatic = mockStatic(Customer.class);
             MockedStatic<PaymentIntent> intentStatic = mockStatic(PaymentIntent.class)) {

            customerStatic.when(() -> Customer.search(any(CustomerSearchParams.class))).thenReturn(emptySearch);
            customerStatic.when(() -> Customer.create(any(CustomerCreateParams.class))).thenReturn(createdCustomer);
            intentStatic.when(() -> PaymentIntent.create(any(PaymentIntentCreateParams.class))).thenReturn(expectedIntent);

            PaymentIntent result = stripeService.paymentIntent(buildPaymentDto());

            assertThat(result.getId()).isEqualTo("pi_new_123");
            customerStatic.verify(() -> Customer.create(any(CustomerCreateParams.class)));
            intentStatic.verify(() -> PaymentIntent.create(any(PaymentIntentCreateParams.class)));
        }
    }

    @Test
    void paymentIntent_whenCustomerExists_shouldReuseCustomerAndCreatePaymentIntent() throws StripeException {
        CustomerSearchResult searchResult = mock(CustomerSearchResult.class);
        Customer existingCustomer = mock(Customer.class);
        PaymentIntent expectedIntent = mock(PaymentIntent.class);

        when(existingCustomer.getId()).thenReturn("cus_existing_456");
        when(searchResult.getData()).thenReturn(List.of(existingCustomer));
        when(expectedIntent.getId()).thenReturn("pi_existing_456");

        try (MockedStatic<Customer> customerStatic = mockStatic(Customer.class);
             MockedStatic<PaymentIntent> intentStatic = mockStatic(PaymentIntent.class)) {

            customerStatic.when(() -> Customer.search(any(CustomerSearchParams.class))).thenReturn(searchResult);
            intentStatic.when(() -> PaymentIntent.create(any(PaymentIntentCreateParams.class))).thenReturn(expectedIntent);

            PaymentIntent result = stripeService.paymentIntent(buildPaymentDto());

            assertThat(result.getId()).isEqualTo("pi_existing_456");
            customerStatic.verify(() -> Customer.create(any(CustomerCreateParams.class)), never());
            intentStatic.verify(() -> PaymentIntent.create(any(PaymentIntentCreateParams.class)));
        }
    }
}
