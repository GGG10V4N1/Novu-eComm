package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.exception.APIException;
import com.soft.ecommerce.exception.ResourceNotFoundException;
import com.soft.ecommerce.model.Cart;
import com.soft.ecommerce.model.CartItem;
import com.soft.ecommerce.model.Product;
import com.soft.ecommerce.model.User;
import com.soft.ecommerce.payload.CartDTO;
import com.soft.ecommerce.payload.CartItemDTO;
import com.soft.ecommerce.repository.CartItemRepository;
import com.soft.ecommerce.repository.CartRepository;
import com.soft.ecommerce.repository.ProductRepository;
import com.soft.ecommerce.utils.AuthUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    private AuthUtil authUtil;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Spy
    private ModelMapper modelMapper = new ModelMapper();

    @InjectMocks
    private CartServiceImpl cartService;

    private User buildBuyer() {
        return User.builder().id(1L).username("buyer").email("buyer@demo.pe").build();
    }

    private Product buildProduct(Long id, String name, Integer stock, Double price, Double specialPrice, Double discount) {
        return new Product(id, name, "Desc", stock, price, discount, specialPrice, "", null, null);
    }

    @Test
    void addProductToCart_whenNewCartAndValidStock_shouldCreateCartAndAddItem() {
        User buyer = buildBuyer();
        Product product = buildProduct(5L, "Keyboard", 10, 120.0, 100.0, 16.67);
        Cart savedNewCart = Cart.builder().id(10L).totalAmount(0.0).user(buyer).cartItems(new ArrayList<>()).build();

        when(authUtil.loggedInEmail()).thenReturn(buyer.getEmail());
        when(authUtil.loggedInUser()).thenReturn(buyer);
        when(cartRepository.findByEmail(buyer.getEmail())).thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> {
            Cart c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(savedNewCart.getId());
            }
            return c;
        });
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.empty());

        CartDTO result = cartService.addProductToCart(5L, 2);

        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.getTotalAmount()).isEqualTo(240.0);
        assertThat(result.getProducts()).hasSize(1);
        assertThat(result.getProducts().get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    void addProductToCart_whenProductAlreadyInCart_shouldThrowApiException() {
        Cart existingCart = Cart.builder().id(10L).totalAmount(0.0).cartItems(new ArrayList<>()).build();
        Product product = buildProduct(5L, "Keyboard", 10, 120.0, 100.0, 0.0);

        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(existingCart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.of(new CartItem()));

        assertThatThrownBy(() -> cartService.addProductToCart(5L, 1))
                .isInstanceOf(APIException.class)
                .hasMessageContaining("already exists in the cart");
    }

    @Test
    void addProductToCart_whenOutOfStock_shouldThrowApiException() {
        Cart existingCart = Cart.builder().id(10L).totalAmount(0.0).cartItems(new ArrayList<>()).build();
        Product product = buildProduct(5L, "Keyboard", 0, 120.0, 100.0, 0.0);

        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(existingCart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addProductToCart(5L, 1))
                .isInstanceOf(APIException.class)
                .hasMessageContaining("is not available");
    }

    @Test
    void addProductToCart_whenRequestedExceedsStock_shouldThrowApiException() {
        Cart existingCart = Cart.builder().id(10L).totalAmount(0.0).cartItems(new ArrayList<>()).build();
        Product product = buildProduct(5L, "Keyboard", 3, 120.0, 100.0, 0.0);

        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(existingCart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addProductToCart(5L, 5))
                .isInstanceOf(APIException.class)
                .hasMessageContaining("Only 3 items");
    }

    @Test
    void addProductToCart_whenProductNotFound_shouldThrowResourceNotFoundException() {
        Cart existingCart = Cart.builder().id(10L).totalAmount(0.0).cartItems(new ArrayList<>()).build();
        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(existingCart));
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addProductToCart(99L, 1))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findAllCarts_whenCartsExist_shouldReturnDtoList() {
        Product product = buildProduct(5L, "Mouse", 10, 50.0, 45.0, 10.0);
        CartItem item = CartItem.builder().id(1L).product(product).quantity(2).price(45.0).discount(10.0).build();
        Cart cart = Cart.builder().id(10L).totalAmount(90.0).cartItems(new ArrayList<>(List.of(item))).build();

        when(cartRepository.findAll()).thenReturn(List.of(cart));

        List<CartDTO> result = cartService.findAllCarts();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProducts()).hasSize(1);
        assertThat(result.get(0).getProducts().get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    void findAllCarts_whenNoCarts_shouldThrowApiException() {
        when(cartRepository.findAll()).thenReturn(List.of());

        assertThatThrownBy(() -> cartService.findAllCarts())
                .isInstanceOf(APIException.class)
                .hasMessage("No carts exist");
    }

    @Test
    void updateProductQuantityInCart_whenPositiveDeltaValid_shouldIncrementQuantityAndTotal() {
        Product product = buildProduct(5L, "Mouse", 10, 50.0, 40.0, 20.0);
        Cart cart = Cart.builder().id(10L).totalAmount(40.0).cartItems(new ArrayList<>()).build();
        CartItem cartItem = CartItem.builder().id(1L).cart(cart).product(product).quantity(1).price(40.0).discount(20.0).build();
        cart.addCartItem(cartItem);

        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(cart));
        when(cartRepository.findById(10L)).thenReturn(Optional.of(cart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.of(cartItem));

        CartDTO result = cartService.updateProductQuantityInCart(5L, 2);

        assertThat(cartItem.getQuantity()).isEqualTo(3);
        assertThat(result.getTotalAmount()).isEqualTo(120.0);
        verify(cartRepository).save(cart);
    }

    @Test
    void updateProductQuantityInCart_whenResultingQuantityZero_shouldRemoveItemFromCart() {
        Product product = buildProduct(5L, "Mouse", 10, 50.0, 40.0, 20.0);
        Cart cart = Cart.builder().id(10L).totalAmount(40.0).cartItems(new ArrayList<>()).build();
        CartItem cartItem = CartItem.builder().id(1L).cart(cart).product(product).quantity(1).price(40.0).discount(20.0).build();
        cart.addCartItem(cartItem);

        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(cart));
        when(cartRepository.findById(10L)).thenReturn(Optional.of(cart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.of(cartItem));

        CartDTO result = cartService.updateProductQuantityInCart(5L, -1);

        assertThat(result.getTotalAmount()).isZero();
        assertThat(result.getProducts()).isEmpty();
        assertThat(cart.getCartItems()).isEmpty();
    }

    @Test
    void updateProductQuantityInCart_whenResultingQuantityNegative_shouldThrowApiException() {
        Product product = buildProduct(5L, "Mouse", 10, 50.0, 40.0, 20.0);
        Cart cart = Cart.builder().id(10L).totalAmount(40.0).cartItems(new ArrayList<>()).build();
        CartItem cartItem = CartItem.builder().id(1L).cart(cart).product(product).quantity(1).price(40.0).build();

        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(cart));
        when(cartRepository.findById(10L)).thenReturn(Optional.of(cart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.of(cartItem));

        assertThatThrownBy(() -> cartService.updateProductQuantityInCart(5L, -2))
                .isInstanceOf(APIException.class)
                .hasMessage("Quantity cannot be negative");
    }

    @Test
    void updateProductInCarts_whenValid_shouldRecalculateCartItemAndTotal() {
        Product product = buildProduct(5L, "Monitor", 10, 300.0, 270.0, 10.0);
        Cart cart = Cart.builder().id(10L).totalAmount(600.0).cartItems(new ArrayList<>()).build();
        CartItem cartItem = CartItem.builder().id(1L).cart(cart).product(product).quantity(2).price(300.0).build();

        when(cartRepository.findById(10L)).thenReturn(Optional.of(cart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.of(cartItem));

        cartService.updateProductInCarts(10L, 5L);

        assertThat(cartItem.getPrice()).isEqualTo(270.0);
        assertThat(cart.getTotalAmount()).isEqualTo(540.0);
        verify(cartItemRepository).save(cartItem);
    }

    @Test
    void deleteProductFromCart_whenItemExists_shouldRemoveAndUpdateTotal() {
        Product product = buildProduct(5L, "Silla", 10, 100.0, 90.0, 10.0);
        Cart cart = Cart.builder().id(10L).totalAmount(180.0).cartItems(new ArrayList<>()).build();
        CartItem cartItem = CartItem.builder().id(1L).cart(cart).product(product).quantity(2).price(90.0).build();
        cart.addCartItem(cartItem);

        when(cartRepository.findById(10L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByProductIdAndCartId(5L, 10L)).thenReturn(Optional.of(cartItem));

        String msg = cartService.deleteProductFromCart(10L, 5L);

        assertThat(cart.getTotalAmount()).isZero();
        assertThat(cart.getCartItems()).isEmpty();
        assertThat(msg).contains("Silla");
    }

    @Test
    void createOrUpdateCartWithItems_whenCartHasPreviousItems_shouldReplaceItemsAndRecalculateTotal() {
        User buyer = buildBuyer();
        Product p1 = buildProduct(1L, "P1", 10, 100.0, 90.0, 10.0);
        Product p2 = buildProduct(2L, "P2", 10, 50.0, 50.0, 0.0);

        CartItem oldItem = CartItem.builder().id(99L).build();
        Cart existingCart = Cart.builder().id(10L).totalAmount(999.0).user(buyer).cartItems(new ArrayList<>(List.of(oldItem))).build();

        when(authUtil.loggedInEmail()).thenReturn(buyer.getEmail());
        when(cartRepository.findByEmail(buyer.getEmail())).thenReturn(Optional.of(existingCart));
        when(productRepository.findById(1L)).thenReturn(Optional.of(p1));
        when(productRepository.findById(2L)).thenReturn(Optional.of(p2));

        String msg = cartService.createOrUpdateCartWithItems(List.of(
                new CartItemDTO(1L, 2),
                new CartItemDTO(2L, 1)
        ));

        assertThat(msg).isEqualTo("Cart created/updated with new items successfully");
        assertThat(existingCart.getTotalAmount()).isEqualTo(230.0);
        verify(cartItemRepository).deleteAllByCartId(10L);
        verify(cartRepository).save(existingCart);
    }

    @Test
    void findCartById_whenCartExists_shouldReturnCartDto() {
        Cart cart = Cart.builder().id(10L).totalAmount(120.0).cartItems(new ArrayList<>()).build();
        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.of(cart));
        when(cartRepository.findByEmailAndCartId("buyer@demo.pe", 10L)).thenReturn(Optional.of(cart));

        CartDTO result = cartService.findCartById();

        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.getTotalAmount()).isEqualTo(120.0);
    }

    @Test
    void findCartById_whenCartNotFound_shouldThrowResourceNotFoundException() {
        when(authUtil.loggedInEmail()).thenReturn("buyer@demo.pe");
        when(cartRepository.findByEmail("buyer@demo.pe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.findCartById())
                .isInstanceOf(ResourceNotFoundException.class);
        verify(cartRepository, never()).findByEmailAndCartId(any(), any());
    }
}
