package com.soft.ecommerce.utils;

import com.soft.ecommerce.exception.APIException;
import com.soft.ecommerce.payload.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RefactorMethodsTest {

    @Test
    void buildPageable_whenAscAndDesc_shouldBuildCorrectSortDirection() {
        Pageable asc = RefactorMethods.buildPageable(1, 20, "price", "asc");
        Pageable desc = RefactorMethods.buildPageable(0, 10, "id", "desc");

        assertThat(asc.getPageNumber()).isEqualTo(1);
        assertThat(asc.getPageSize()).isEqualTo(20);
        assertThat(asc.getSort().getOrderFor("price").getDirection()).isEqualTo(Sort.Direction.ASC);

        assertThat(desc.getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void getPageResponse_whenContentPresent_shouldMapItemsAndPaginationMetadata() {
        Page<String> page = new PageImpl<>(List.of("alpha", "beta"), PageRequest.of(0, 2), 4);

        PageResponse<Integer> result = RefactorMethods.getPageResponse(page, String::length, "Empty");

        assertThat(result.getContent()).containsExactly(5, 4);
        assertThat(result.getTotalElements()).isEqualTo(4L);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getLastPage()).isFalse();
    }

    @Test
    void getPageResponse_whenContentEmpty_shouldThrowApiException() {
        assertThatThrownBy(() -> RefactorMethods.getPageResponse(Page.<String>empty(), String::length, "No items"))
                .isInstanceOf(APIException.class)
                .hasMessage("No items");
    }
}
