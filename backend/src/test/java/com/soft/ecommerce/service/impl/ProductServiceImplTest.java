package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.exception.APIException;
import com.soft.ecommerce.exception.ResourceNotFoundException;
import com.soft.ecommerce.model.Cart;
import com.soft.ecommerce.model.Category;
import com.soft.ecommerce.model.Product;
import com.soft.ecommerce.model.User;
import com.soft.ecommerce.payload.CartDTO;
import com.soft.ecommerce.payload.PageResponse;
import com.soft.ecommerce.payload.ProductDTO;
import com.soft.ecommerce.repository.CartRepository;
import com.soft.ecommerce.repository.CategoryRepository;
import com.soft.ecommerce.repository.ProductRepository;
import com.soft.ecommerce.service.api.FileService;
import com.soft.ecommerce.utils.AuthUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Spy
    private ModelMapper modelMapper = new ModelMapper();

    @Mock
    private CartServiceImpl cartServiceImpl;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private FileService fileService;

    @Mock
    private AuthUtil authUtil;

    @InjectMocks
    private ProductServiceImpl productService;

    private User buildSeller(Long id) {
        return User.builder().id(id).username("seller_" + id).email("seller" + id + "@demo.pe").build();
    }

    private Category buildCategory(Long id, String name, List<Product> products) {
        return new Category(id, name, new ArrayList<>(products));
    }

    private Product buildProduct(Long id, String name, Double price, Double discount, Double specialPrice, Integer qty) {
        return new Product(id, name, "Desc " + name, qty, price, discount, specialPrice, "https://cdn.example/" + id + ".jpg", null, null);
    }

    @Test
    void addProduct_whenDiscountPresentAndSpecialPriceNull_shouldComputeSpecialPriceAndBindSeller() {
        User seller = buildSeller(10L);
        Category category = buildCategory(4L, "Tecnología", List.of());
        ProductDTO dto = new ProductDTO(null, "Audífonos Pro", "Cancelación activa", 15, 200.0, null, 10.0, null);

        when(categoryRepository.findById(4L)).thenReturn(Optional.of(category));
        when(authUtil.loggedInUser()).thenReturn(seller);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(50L);
            return p;
        });

        ProductDTO result = productService.addProduct(4L, dto);

        assertThat(result.getId()).isEqualTo(50L);
        assertThat(result.getSpecialPrice()).isEqualTo(180.0);
        assertThat(result.getImage()).isEmpty();
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void addProduct_whenDiscountIsNull_shouldDefaultToZeroAndSetSpecialPriceEqualPrice() {
        User seller = buildSeller(10L);
        Category category = buildCategory(4L, "Hogar", List.of());
        ProductDTO dto = new ProductDTO(null, "Lámpara LED", "Luz cálida", 20, 80.0, null, null, null);

        when(categoryRepository.findById(4L)).thenReturn(Optional.of(category));
        when(authUtil.loggedInUser()).thenReturn(seller);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductDTO result = productService.addProduct(4L, dto);

        assertThat(result.getDiscount()).isZero();
        assertThat(result.getSpecialPrice()).isEqualTo(80.0);
    }

    @Test
    void addProduct_whenDuplicateNameInCategory_shouldThrowApiException() {
        Product existing = buildProduct(1L, "Laptop Gamer", 1000.0, 0.0, 1000.0, 5);
        Category category = buildCategory(1L, "Laptops", List.of(existing));
        ProductDTO dto = new ProductDTO(null, "laptop gamer", "Otra descripción", 5, 900.0, null, 0.0, null);

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> productService.addProduct(1L, dto))
                .isInstanceOf(APIException.class)
                .hasMessageContaining("already exists in category Laptops");

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void addProduct_whenCategoryNotFound_shouldThrowResourceNotFoundException() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        ProductDTO dto = new ProductDTO(null, "Item", "Desc", 5, 10.0, null, 0.0, null);

        assertThatThrownBy(() -> productService.addProduct(99L, dto))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findAllProducts_withKeywordAndCategory_shouldReturnMappedPageResponse() {
        Product p = buildProduct(1L, "Mouse Pro", 50.0, 10.0, 45.0, 12);
        Page<Product> page = new PageImpl<>(List.of(p), PageRequest.of(0, 10), 1);

        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), any(Pageable.class)))
                .thenReturn(page);

        PageResponse<ProductDTO> response = productService.findAllProducts(0, 10, "id", "asc", "Mouse", "Tecnología");

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getName()).isEqualTo("Mouse Pro");
        assertThat(response.getTotalElements()).isEqualTo(1L);
    }

    @Test
    void findAllProducts_whenEmptyPage_shouldThrowApiException() {
        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        assertThatThrownBy(() -> productService.findAllProducts(0, 10, "id", "asc", null, null))
                .isInstanceOf(APIException.class)
                .hasMessage("NO PRODUCTS HAVE BEEN ADDED YET");
    }

    @Test
    void findAllProductsForSeller_shouldQueryByLoggedInUserAndReturnPageResponse() {
        User seller = buildSeller(7L);
        Product p = buildProduct(2L, "Teclado", 100.0, 5.0, 95.0, 8);
        Page<Product> page = new PageImpl<>(List.of(p), PageRequest.of(0, 10), 1);

        when(authUtil.loggedInUser()).thenReturn(seller);
        when(productRepository.findByUser(any(User.class), any(Pageable.class))).thenReturn(page);

        PageResponse<ProductDTO> response = productService.findAllProductsForSeller(0, 10, "id", "asc");

        assertThat(response.getContent()).hasSize(1);
        verify(productRepository).findByUser(seller, PageRequest.of(0, 10, org.springframework.data.domain.Sort.by("id").ascending()));
    }

    @Test
    void findProductsByCategory_whenCategoryExists_shouldReturnPagedProducts() {
        Category category = buildCategory(2L, "Cocina", List.of());
        Product p = buildProduct(3L, "Cafetera", 200.0, 10.0, 180.0, 10);
        Page<Product> page = new PageImpl<>(List.of(p), PageRequest.of(0, 10), 1);

        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(productRepository.findByCategoryOrderByPriceAsc(any(Category.class), any(Pageable.class))).thenReturn(page);

        PageResponse<ProductDTO> response = productService.findProductsByCategory(0, 10, "price", "asc", 2L);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getName()).isEqualTo("Cafetera");
    }

    @Test
    void findProductsByCategory_whenCategoryNotFound_shouldThrowResourceNotFoundException() {
        when(categoryRepository.findById(55L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findProductsByCategory(0, 10, "id", "asc", 55L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findProductsByKeyword_whenMatchesFound_shouldReturnPagedProducts() {
        Product p = buildProduct(4L, "Monitor 4K", 400.0, 0.0, 400.0, 6);
        Page<Product> page = new PageImpl<>(List.of(p), PageRequest.of(0, 10), 1);

        when(productRepository.findByNameContainingIgnoreCase(any(String.class), any(Pageable.class))).thenReturn(page);

        PageResponse<ProductDTO> response = productService.findProductsByKeyword("Monitor", 0, 10, "id", "asc");

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getName()).isEqualTo("Monitor 4K");
    }

    @Test
    void updateProduct_whenProductExists_shouldSaveAndPropagateUpdatesToCarts() {
        Product existing = buildProduct(11L, "Viejo", 100.0, 0.0, 100.0, 5);
        ProductDTO changes = new ProductDTO(null, "Nuevo", "New desc", 10, 120.0, 108.0, 10.0, null);
        Cart cart1 = Cart.builder().id(30L).totalAmount(100.0).cartItems(new ArrayList<>()).build();
        CartDTO cartDTO1 = new CartDTO(30L, 100.0, new ArrayList<>());

        when(productRepository.findById(11L)).thenReturn(Optional.of(existing));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cartRepository.findAllByProductId(11L)).thenReturn(List.of(cart1));
        when(cartServiceImpl.cartToCartDTO(cart1)).thenReturn(cartDTO1);

        ProductDTO result = productService.updateProduct(11L, changes);

        assertThat(result.getName()).isEqualTo("Nuevo");
        assertThat(result.getSpecialPrice()).isEqualTo(108.0);
        verify(cartServiceImpl).updateProductInCarts(30L, 11L);
    }

    @Test
    void updateProduct_whenProductNotFound_shouldThrowResourceNotFoundException() {
        when(productRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.updateProduct(404L, new ProductDTO()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateProductImage_whenValidImage_shouldUploadAndSaveImageUrl() throws IOException {
        Product existing = buildProduct(12L, "Silla", 200.0, 0.0, 200.0, 10);
        MultipartFile file = mock(MultipartFile.class);

        when(productRepository.findById(12L)).thenReturn(Optional.of(existing));
        when(fileService.uploadImage(file)).thenReturn("https://res.cloudinary.com/demo/image.jpg");
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductDTO result = productService.updateProductImage(12L, file);

        assertThat(result.getImage()).isEqualTo("https://res.cloudinary.com/demo/image.jpg");
        verify(productRepository).save(existing);
    }

    @Test
    void updateProductImage_whenProductNotFound_shouldThrowResourceNotFoundException() {
        MultipartFile file = mock(MultipartFile.class);
        when(productRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.updateProductImage(77L, file))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteProduct_whenProductExists_shouldRemoveFromCartsAndDeleteProduct() {
        Product existing = buildProduct(15L, "Termo", 40.0, 0.0, 40.0, 30);
        Cart cart1 = Cart.builder().id(80L).build();

        when(productRepository.findById(15L)).thenReturn(Optional.of(existing));
        when(cartRepository.findAllByProductId(15L)).thenReturn(List.of(cart1));

        ProductDTO result = productService.deleteProduct(15L);

        assertThat(result.getId()).isEqualTo(15L);
        verify(cartServiceImpl).deleteProductFromCart(80L, 15L);
        verify(productRepository).delete(existing);
    }

}
