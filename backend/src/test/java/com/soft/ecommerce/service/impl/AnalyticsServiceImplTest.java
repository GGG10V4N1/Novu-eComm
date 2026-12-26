package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.model.User;
import com.soft.ecommerce.payload.AnalyticsResponse;
import com.soft.ecommerce.repository.OrderRepository;
import com.soft.ecommerce.repository.ProductRepository;
import com.soft.ecommerce.utils.AuthUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private AuthUtil authUtil;

    @InjectMocks
    private AnalyticsServiceImpl analyticsService;

    @Test
    void getAnalyticsData_whenRevenuePresent_shouldReturnFormattedMetrics() {
        when(productRepository.count()).thenReturn(25L);
        when(orderRepository.count()).thenReturn(14L);
        when(orderRepository.getTotalRevenue()).thenReturn(3248.60);

        AnalyticsResponse result = analyticsService.getAnalyticsData();

        assertThat(result.getProductCount()).isEqualTo("25");
        assertThat(result.getTotalOrders()).isEqualTo("14");
        assertThat(result.getTotalRevenue()).isEqualTo("3248.6");
    }

    @Test
    void getAnalyticsData_whenRevenueIsNull_shouldDefaultToZero() {
        when(productRepository.count()).thenReturn(0L);
        when(orderRepository.count()).thenReturn(0L);
        when(orderRepository.getTotalRevenue()).thenReturn(null);

        AnalyticsResponse result = analyticsService.getAnalyticsData();

        assertThat(result.getProductCount()).isEqualTo("0");
        assertThat(result.getTotalOrders()).isEqualTo("0");
        assertThat(result.getTotalRevenue()).isEqualTo("0.0");
    }

    @Test
    void getSellerAnalyticsData_shouldScopeMetricsToLoggedInSeller() {
        User seller = User.builder().id(90001L).username("techstore_pe").build();
        when(authUtil.loggedInUser()).thenReturn(seller);
        when(productRepository.countByUser(seller)).thenReturn(4L);
        when(orderRepository.countDistinctBySellerId(90001L)).thenReturn(4L);
        when(orderRepository.getTotalRevenueBySellerId(90001L)).thenReturn(1266.07);

        AnalyticsResponse result = analyticsService.getSellerAnalyticsData();

        assertThat(result.getProductCount()).isEqualTo("4");
        assertThat(result.getTotalOrders()).isEqualTo("4");
        assertThat(result.getTotalRevenue()).isEqualTo("1266.07");
    }

    @Test
    void getSellerAnalyticsData_whenSellerRevenueNull_shouldDefaultToZero() {
        User seller = User.builder().id(90002L).username("novuhome_shop").build();
        when(authUtil.loggedInUser()).thenReturn(seller);
        when(productRepository.countByUser(seller)).thenReturn(4L);
        when(orderRepository.countDistinctBySellerId(90002L)).thenReturn(0L);
        when(orderRepository.getTotalRevenueBySellerId(90002L)).thenReturn(null);

        AnalyticsResponse result = analyticsService.getSellerAnalyticsData();

        assertThat(result.getTotalRevenue()).isEqualTo("0.0");
    }
}
