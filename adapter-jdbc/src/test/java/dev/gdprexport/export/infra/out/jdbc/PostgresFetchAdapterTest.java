package dev.gdprexport.export.infra.out.jdbc;

import dev.gdprexport.export.domain.FetchException;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetExtractor;
import dev.gdprexport.export.domain.DatasetSpec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class PostgresFetchAdapterTest {

    private static final String USER_ID = "2f6c1b52-5d5c-4d57-9a53-0e6f9d3c1a11";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    private static PGSimpleDataSource dataSource;
    private final PostgresFetchAdapter adapter = new PostgresFetchAdapter("shop", dataSource);

    @BeforeAll
    static void createShop() throws SQLException {
        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        run("""
                CREATE TABLE customers (id INTEGER PRIMARY KEY, email TEXT, nickname TEXT, password_hash TEXT);
                CREATE TABLE orders (id INTEGER PRIMARY KEY, customer_id INTEGER, total_cents INTEGER);
                CREATE TABLE order_items (id INTEGER PRIMARY KEY, order_id INTEGER, sku TEXT);
                CREATE TABLE devices (id UUID PRIMARY KEY, label TEXT);
                INSERT INTO customers VALUES (1, 'ada@example.org', NULL, 'x1'), (2, 'bob@example.org', 'bob', 'x2');
                INSERT INTO orders VALUES (10, 1, 500), (11, 1, 900), (12, 2, 100);
                INSERT INTO order_items VALUES (100, 10, 'book'), (101, 10, 'pen'), (102, 11, 'lamp'), (103, 12, 'desk');
                INSERT INTO devices VALUES ('%s', 'laptop');
                """.formatted(USER_ID));
    }

    @Test
    void supportsOnlyItsOwnSource() {
        assertThat(adapter.supports("shop")).isTrue();
        assertThat(adapter.supports("elsewhere")).isFalse();
    }

    @Test
    void readsRowsMatchingAnIntegerColumnFromATextKey() {
        List<DataRecord> rows = adapter.fetch(dataset("orders", "customer_id"), "1").toList();

        assertThat(rows).extracting(row -> row.get("id")).containsExactlyInAnyOrder(10, 11);
    }

    @Test
    void readsRowsMatchingAnIntegerColumnFromAnIntegerKey() {
        assertThat(adapter.fetch(dataset("order_items", "order_id"), 10).toList()).hasSize(2);
    }

    @Test
    void readsRowsMatchingAUuidColumnFromATextKey() {
        List<DataRecord> rows = adapter.fetch(dataset("devices", "id"), USER_ID).toList();

        assertThat(rows).extracting(row -> row.get("label")).containsExactly("laptop");
    }

    @Test
    void keepsColumnOrderAndNullValues() {
        DataRecord customer = adapter.fetch(dataset("customers", "id"), "1").findFirst().orElseThrow();

        assertThat(customer.fields().keySet()).containsExactly("id", "email", "nickname", "password_hash");
        assertThat(customer.fields()).containsEntry("nickname", null);
    }

    @Test
    void returnsNothingWhenNoRowMatches() {
        assertThat(adapter.fetch(dataset("orders", "customer_id"), "999")).isEmpty();
    }

    @Test
    void refusesANameThatCouldInjectSql() {
        DatasetSpec hostile = dataset("customers; DROP TABLE customers", "id");

        assertThatThrownBy(() -> adapter.fetch(hostile, "1")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void wrapsDatabaseFailuresWithoutLeakingTheKey() {
        assertThatThrownBy(() -> adapter.fetch(dataset("missing_table", "id"), "ada@example.org"))
                .isInstanceOf(FetchException.class)
                .hasMessage("failed to fetch dataset 'missing_table'");
    }

    @Test
    void feedsTheExtractorWithNestedRelations() {
        DatasetSpec items = DatasetSpec.named("items").source("shop").entity("order_items").matchField("order_id")
                .parentField("id").build();
        DatasetSpec orders = DatasetSpec.named("orders").source("shop").entity("orders").matchField("customer_id")
                .parentField("id").exclude("customer_id").alias("total_cents", "total").child(items).build();
        DatasetSpec customers = DatasetSpec.named("customers").source("shop").entity("customers").matchField("id")
                .exclude("password_hash").child(orders).build();

        DataRecord ada = new DatasetExtractor(List.of(adapter), List.of()).extract(customers, "1").findFirst().orElseThrow();

        assertThat(ada.fields()).containsOnlyKeys("id", "email", "nickname");
        assertThat(ada.children().get("orders")).hasSize(2)
                .allSatisfy(order -> assertThat(order.fields()).containsOnlyKeys("id", "total"));
        assertThat(ada.children().get("orders").getFirst().children().get("items"))
                .extracting(item -> item.get("sku")).containsExactlyInAnyOrder("book", "pen");
    }

    private static DatasetSpec dataset(String entity, String matchField) {
        return DatasetSpec.named(entity).source("shop").entity(entity).matchField(matchField).build();
    }

    private static void run(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
