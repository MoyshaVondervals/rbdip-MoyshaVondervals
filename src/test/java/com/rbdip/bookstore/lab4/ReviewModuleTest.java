package com.rbdip.bookstore.lab4;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.order.CreateOrderRequest;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import com.rbdip.bookstore.review.PurchaseHistory;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class ReviewModuleTest extends AbstractIntegrationTest {

    @Autowired
    private PurchaseHistory purchaseHistory;

    @Test
    void preservesReviewsWithAndWithoutPurchases() {
        var product = restTemplate.postForEntity("/products", Map.of("name", "Review Book", "price", 10), Map.class);
        assertThat(product.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        long productId = ((Number) product.getBody().get("id")).longValue();
        assertThat(purchaseHistory.hasPurchases()).isFalse();
        postReview(productId, Map.of("rating", 4));
        assertReviews(productId, List.of(Map.of("authorName", "anonymous", "rating", 4, "comment", "")));

        var order = new CreateOrderRequest("Review Customer", "Address", null, null, null,
                List.of(new CreateOrderRequest.Item(productId, 1)));
        assertThat(restTemplate.postForEntity("/orders", order, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(purchaseHistory.hasPurchases()).isTrue();
        postReview(productId, Map.of("authorName", "Reader", "rating", 5, "comment", "Good"));
        assertReviews(productId, List.of(
                Map.of("authorName", "anonymous", "rating", 4, "comment", ""),
                Map.of("authorName", "Reader", "rating", 5, "comment", "Good")));

        jdbcTemplate.execute("DELETE FROM order_items");
        assertThat(purchaseHistory.hasPurchases()).isFalse();
    }

    private void postReview(long productId, Map<String, Object> body) {
        var response = restTemplate.postForEntity("/products/" + productId + "/reviews", body, Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().get("id")).isNotNull();
    }

    private void assertReviews(long productId, List<Map<String, Object>> expected) {
        var response = restTemplate.getForEntity("/products/" + productId + "/reviews", List.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactlyInAnyOrderElementsOf(expected);
    }
}
