package com.rbdip.bookstore.lab4;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.order.CreateOrderRequest;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class OrderListingTest extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @ParameterizedTest
    @ValueSource(ints = {1, 8})
    void listsDistinctCustomersAndAllItemsInOneQuery(int orderCount) {
        for (int i = 0; i < orderCount; i++) {
            long productId = createProduct("Book " + i);
            var request = new CreateOrderRequest("Listing Customer " + i, "Address " + i, null, null, null,
                    List.of(new CreateOrderRequest.Item(productId, 1), new CreateOrderRequest.Item(productId, 2)));
            assertThat(restTemplate.postForEntity("/orders", request, Map.class).getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);
        }
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        var response = restTemplate.getForEntity("/orders", List.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(orderCount);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        for (int i = 0; i < orderCount; i++) {
            Map<?, ?> order = (Map<?, ?>) response.getBody().get(i);
            assertThat(order.get("customerFullName")).isEqualTo("Listing Customer " + i);
            assertThat(order.get("items")).isEqualTo(List.of(
                    Map.of("productName", "Book " + i, "quantity", 1),
                    Map.of("productName", "Book " + i, "quantity", 2)));
        }
    }

    @Test
    void includesOrdersWithoutItems() {
        assertThat(restTemplate.getForEntity("/orders", List.class).getBody()).isEmpty();
        Long customerId = jdbcTemplate.queryForObject("""
                INSERT INTO customers (first_name, last_name, customer_address)
                VALUES ('Empty', 'Order', 'Address') RETURNING id
                """, Long.class);
        jdbcTemplate.update("INSERT INTO orders (customer_id) VALUES (?)", customerId);

        var response = restTemplate.getForEntity("/orders", List.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
        Map<?, ?> order = (Map<?, ?>) response.getBody().getFirst();
        assertThat(order.get("customerFullName")).isEqualTo("Empty Order");
        assertThat((List<?>) order.get("items")).isEmpty();
    }

    private long createProduct(String name) {
        var response = restTemplate.postForEntity("/products", Map.of("name", name, "price", 10), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return ((Number) response.getBody().get("id")).longValue();
    }
}
