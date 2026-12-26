package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.exception.APIException;
import com.soft.ecommerce.exception.ResourceNotFoundException;
import com.soft.ecommerce.model.Category;
import com.soft.ecommerce.payload.CategoryDTO;
import com.soft.ecommerce.payload.PageResponse;
import com.soft.ecommerce.repository.CategoryRepository;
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

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Spy
    private ModelMapper modelMapper = new ModelMapper();

    @InjectMocks
    private CategoryServiceImpl categoryService;

    @Test
    void addCategory_whenNameDoesNotExist_shouldSaveAndReturnDto() {
        CategoryDTO request = new CategoryDTO(null, "Electrónica");
        Category saved = new Category(1L, "Electrónica", List.of());

        when(categoryRepository.findByNameIgnoreCase("Electrónica")).thenReturn(Optional.empty());
        when(categoryRepository.save(any(Category.class))).thenReturn(saved);

        CategoryDTO result = categoryService.addCategory(request);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getName()).isEqualTo("Electrónica");
        verify(categoryRepository).save(any(Category.class));
    }

    @Test
    void addCategory_whenNameAlreadyExists_shouldThrowApiException() {
        CategoryDTO request = new CategoryDTO(null, "Electrónica");
        Category existing = new Category(1L, "Electrónica", List.of());

        when(categoryRepository.findByNameIgnoreCase("Electrónica")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> categoryService.addCategory(request))
                .isInstanceOf(APIException.class)
                .hasMessageContaining("already exists");

        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void findAllCategories_whenCategoriesExist_shouldReturnPageResponse() {
        List<Category> categories = List.of(
                new Category(1L, "Hogar", List.of()),
                new Category(2L, "Tecnología", List.of())
        );
        Page<Category> page = new PageImpl<>(categories, PageRequest.of(0, 10), 2);

        when(categoryRepository.findAll(any(Pageable.class))).thenReturn(page);

        PageResponse<CategoryDTO> response = categoryService.findAllCategories(0, 10, "id", "asc");

        assertThat(response.getContent()).hasSize(2);
        assertThat(response.getTotalElements()).isEqualTo(2L);
        assertThat(response.getPageNumber()).isZero();
        assertThat(response.getContent().get(0).getName()).isEqualTo("Hogar");
    }

    @Test
    void findAllCategories_whenEmpty_shouldThrowApiException() {
        when(categoryRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());

        assertThatThrownBy(() -> categoryService.findAllCategories(0, 10, "id", "asc"))
                .isInstanceOf(APIException.class)
                .hasMessage("NO CATEGORIES HAVE BEEN ADDED YET");
    }

    @Test
    void updateCategory_whenExists_shouldUpdateNameAndReturnDto() {
        Category existing = new Category(5L, "Ropa", List.of());
        CategoryDTO request = new CategoryDTO(null, "Moda y Accesorios");
        Category updated = new Category(5L, "Moda y Accesorios", List.of());

        when(categoryRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(categoryRepository.save(any(Category.class))).thenReturn(updated);

        CategoryDTO result = categoryService.updateCategory(5L, request);

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getName()).isEqualTo("Moda y Accesorios");
        verify(categoryRepository).save(existing);
    }

    @Test
    void updateCategory_whenNotFound_shouldThrowResourceNotFoundException() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.updateCategory(99L, new CategoryDTO(null, "Nueva")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void deleteCategory_whenExists_shouldDeleteAndReturnDto() {
        Category existing = new Category(3L, "Mascotas", List.of());
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(existing));

        CategoryDTO result = categoryService.deleteCategory(3L);

        assertThat(result.getId()).isEqualTo(3L);
        assertThat(result.getName()).isEqualTo("Mascotas");
        verify(categoryRepository).delete(existing);
    }

    @Test
    void deleteCategory_whenNotFound_shouldThrowResourceNotFoundException() {
        when(categoryRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.deleteCategory(404L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(categoryRepository, never()).delete(any(Category.class));
    }
}
