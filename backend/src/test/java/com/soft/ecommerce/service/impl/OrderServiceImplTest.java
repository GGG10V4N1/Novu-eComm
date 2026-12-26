package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.exception.APIException;
import com.soft.ecommerce.exception.ResourceNotFoundException;
import com.soft.ecommerce.model.Address;
import com.soft.ecommerce.model.Cart;
import com.soft.ecommerce.model.CartItem;
import com.soft.ecommerce.model.Order;
import com.soft.ecommerce.model.OrderItem;
import com.soft.ecommerce.model.Payment;
import com.soft.ecommerce.model.Product;
import com.soft.ecommerce.model.User;
import com.soft.ecommerce.payload.OrderDTO;
import com.soft.ecommerce.payload.OrderRequestDTO;
import com.soft.ecommerce.payload.PageResponse;
import com.soft.ecommerce.repository.AddressRepository;
import com.soft.ecommerce.repository.CartRepository;
import com.soft.ecommerce.repository.OrderItemRepository;
import com.soft.ecommerce.repository.OrderRepository;
import com.soft.ecommerce.repository.ProductRepository;
import com.soft.ecommerce.service.api.CartService;
import com.soft.ecommerce.utils.AuthUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private AuthUtil authUtil;

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartService cartService;

    @Spy
    private ModelMapper modelMapper = new ModelMapper();

    @InjectMocks
    private OrderServiceImpl orderService;

    private Address buildAddress() {
        return Address.builder()
                .id(1L)
                .street("Av. Larco 745")
                .buildingName("Suite 4B")
                .city("Lima")
                .state("Lima")
                .country("PE")
                .pincode("15074")
                .build();
    }

    private OrderRequestDTO buildOrderRequest(Long addressId) {
        return new OrderRequestDTO(addressId, "Stripe", "Stripe", "pi_123", "succeeded", "Payment succeeded");
    }

    @Test
    void placeOrder_whenCartHasItems_shouldSaveOrderDecrementStockAndClearCart() {
        String email = "buyer@demo.pe";
        Product product = new Product(10L, "Sony XM5", "ANC", 20, 349.0, 10.0, 314.1, "", null, null);
        Cart cart = Cart.builder().id(5L).totalAmount(628.2).cartItems(new ArrayList<>()).build();
        CartItem cartItem = CartItem.builder().id(1L).cart(cart).product(product).quantity(2).price(314.1).discount(10.0).build();
        cart.addCartItem(cartItem);
        Address address = buildAddress();

        when(authUtil.loggedInEmail()).thenReturn(email);
        when(cartRepository.findByEmail(email)).thenReturn(Optional.of(cart));
        when(addressRepository.findById(1L)).thenReturn(Optional.of(address));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(100L);
            return o;
        });
        when(orderItemRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        OrderDTO result = orderService.placeOrder(buildOrderRequest(1L), "Stripe");

        assertThat(result.getId()).isEqualTo(100L);
        assertThat(result.getStatus()).isEqualTo("Accepted");
        assertThat(result.getAddressId()).isEqualTo(1L);
        assertThat(result.getTotalAmount()).isEqualTo(628.2);
        assertThat(result.getOrderItems()).hasSize(1);
        assertThat(product.getQuantity()).isEqualTo(18);

        verify(productRepository).save(product);
        verify(cartService).deleteProductFromCart(5L, 10L);
    }

    @Test
    void placeOrder_whenCartNotFound_shouldThrowResourceNotFoundException() {
        when(authUtil.loggedInEmail()).thenReturn("missing@demo.pe");
        when(cartRepository.findByEmail("missing@demo.pe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.placeOrder(buildOrderRequest(1L), "Stripe"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void placeOrder_whenAddressNotFound_shouldThrowResourceNotFoundException() {
        Cart cart = Cart.builder().id(5L).totalAmount(100.0).cartItems(new ArrayList<>()).build();
        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(cart));
        when(addressRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.placeOrder(buildOrderRequest(99L), "Stripe"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void placeOrder_whenCartIsEmpty_shouldThrowApiException() {
        Cart emptyCart = Cart.builder().id(5L).totalAmount(0.0).cartItems(new ArrayList<>()).build();
        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(emptyCart));
        when(addressRepository.findById(1L)).thenReturn(Optional.of(buildAddress()));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> orderService.placeOrder(buildOrderRequest(1L), "Stripe"))
                .isInstanceOf(APIException.class)
                .hasMessage("Cart is empty");
        verify(orderItemRepository, never()).saveAll(anyList());
        verify(cartService, never()).deleteProductFromCart(any(), any());
    }

    @Test
    void updateOrder_whenOrderExists_shouldUpdateStatusAndReturnDto() {
        Order order = Order.builder()
                .id(7L)
                .email("buyer@demo.pe")
                .date(LocalDate.now())
                .status("PENDING")
                .totalAmount(200.0)
                .orderItems(new ArrayList<>())
                .build();

        when(orderRepository.findById(7L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderDTO result = orderService.updateOrder(7L, "SHIPPED");

        assertThat(result.getStatus()).isEqualTo("SHIPPED");
        verify(orderRepository).save(order);
    }

    @Test
    void updateOrder_whenOrderNotFound_shouldThrowResourceNotFoundException() {
        when(orderRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.updateOrder(77L, "DELIVERED"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findAllSellerOrders_shouldFilterItemsAndCalculateTotalOnlyForLoggedInSeller() {
        User targetSeller = User.builder().id(101L).username("techstore_pe").build();
        User otherSeller = User.builder().id(202L).username("novuhome_shop").build();

        Product sellerProduct = new Product(1L, "Monitor", "4K", 10, 500.0, 10.0, 450.0, "", null, targetSeller);
        Product otherProduct = new Product(2L, "Cafetera", "Espresso", 10, 200.0, 0.0, 200.0, "", null, otherSeller);

        OrderItem sellerItem = OrderItem.builder().id(11L).product(sellerProduct).quantity(2).price(100.0).discount(10.0).build();
        OrderItem otherItem = OrderItem.builder().id(12L).product(otherProduct).quantity(1).price(200.0).discount(0.0).build();

        Payment payment = Payment.builder().id(1L).method("Visa").pgName("Stripe").build();
        Order mixedOrder = Order.builder()
                .id(50L)
                .email("buyer@demo.pe")
                .date(LocalDate.now())
                .status("CONFIRMED")
                .totalAmount(380.0)
                .payment(payment)
                .orderItems(new ArrayList<>(List.of(sellerItem, otherItem)))
                .build();

        Page<Order> page = new PageImpl<>(List.of(mixedOrder), PageRequest.of(0, 10), 1);

        when(authUtil.loggedInUser()).thenReturn(targetSeller);
        when(orderRepository.findAllBySellerId(any(Long.class), any(Pageable.class))).thenReturn(page);

        PageResponse<OrderDTO> response = orderService.findAllSellerOrders(0, 10, "id", "desc");

        assertThat(response.getContent()).hasSize(1);
        OrderDTO sellerOrderDto = response.getContent().get(0);
        assertThat(sellerOrderDto.getOrderItems()).hasSize(1);
        assertThat(sellerOrderDto.getOrderItems().get(0).getId()).isEqualTo(11L);
        assertThat(sellerOrderDto.getTotalAmount()).isEqualTo(180.0);
    }

    @Test
    void findOrdersByUserEmail_whenOrdersExist_shouldReturnPageResponse() {
        Order order = Order.builder().id(1L).email("buyer@demo.pe").status("DELIVERED").orderItems(new ArrayList<>()).build();
        Page<Order> page = new PageImpl<>(List.of(order), PageRequest.of(0, 10), 1);

        when(orderRepository.findByEmail(any(String.class), any(Pageable.class))).thenReturn(page);

        PageResponse<OrderDTO> response = orderService.findOrdersByUserEmail("buyer@demo.pe", 0, 10, "totalAmount", "desc");

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getEmail()).isEqualTo("buyer@demo.pe");
    }

    @Test
    void findOrdersByUserEmail_whenEmpty_shouldThrowApiException() {
        when(orderRepository.findByEmail(any(String.class), any(Pageable.class))).thenReturn(Page.empty());

        assertThatThrownBy(() -> orderService.findOrdersByUserEmail("buyer@demo.pe", 0, 10, "totalAmount", "desc"))
                .isInstanceOf(APIException.class)
                .hasMessage("YOU HAVE NOT PLACED ANY ORDERS YET");
    }

    @Test
    void findOrderByIdForUser_whenOwnedByUser_shouldReturnDto() {
        Order order = Order.builder().id(9L).email("buyer@demo.pe").status("SHIPPED").orderItems(new ArrayList<>()).build();
        when(orderRepository.findByIdAndEmail(9L, "buyer@demo.pe")).thenReturn(Optional.of(order));

        OrderDTO result = orderService.findOrderByIdForUser(9L, "buyer@demo.pe");

        assertThat(result.getId()).isEqualTo(9L);
        assertThat(result.getStatus()).isEqualTo("SHIPPED");
    }

    @Test
    void findOrderByIdForUser_whenNotFound_shouldThrowResourceNotFoundException() {
        when(orderRepository.findByIdAndEmail(9L, "buyer@demo.pe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.findOrderByIdForUser(9L, "buyer@demo.pe"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
