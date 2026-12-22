package dev.gdprexport.export.infra.out.mongodb;

import dev.gdprexport.export.domain.FetchException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import dev.gdprexport.export.domain.DatasetSpec;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class MongoFetchAdapterTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    private static MongoClient client;
    private MongoDatabase database;
    private MongoFetchAdapter adapter;

    @BeforeAll
    static void connect() {
        client = MongoClients.create(MONGO.getConnectionString());
    }

    @AfterAll
    static void disconnect() {
        client.close();
    }

    @BeforeEach
    void freshDatabase() {
        database = client.getDatabase("test_" + System.nanoTime());
        adapter = new MongoFetchAdapter("crm", database);
    }

    private static DatasetSpec dataset(String entity, String match) {
        return DatasetSpec.named("data").source("crm").entity(entity).matchField(match).build();
    }

    @Test
    void supportsOnlyItsOwnSource() {
        assertThat(adapter.supports("crm")).isTrue();
        assertThat(adapter.supports("shop")).isFalse();
    }

    @Test
    void fetchesOnlyTheDocumentsOfTheSubject() {
        database.getCollection("notes").insertMany(List.of(
                new Document("customer", "42").append("text", "call back"),
                new Document("customer", "42").append("text", "sent invoice"),
                new Document("customer", "43").append("text", "other person")));

        var records = adapter.fetch(dataset("notes", "customer"), "42").toList();

        assertThat(records).extracting(record -> record.get("text")).containsExactlyInAnyOrder("call back", "sent invoice");
    }

    @Test
    void returnsNothingWhenTheSubjectHasNoDocument() {
        assertThat(adapter.fetch(dataset("notes", "customer"), "42")).isEmpty();
    }

    @Test
    void matchesNumericKeysWithoutConvertingThem() {
        database.getCollection("profiles").insertOne(new Document("userId", 42).append("nick", "ada"));

        var records = adapter.fetch(dataset("profiles", "userId"), 42).toList();

        assertThat(records).singleElement().satisfies(record -> assertThat(record.get("nick")).isEqualTo("ada"));
    }

    @Test
    void matchesAnObjectIdGivenAsItsHexText() {
        var id = new ObjectId();
        database.getCollection("profiles").insertOne(new Document("_id", id).append("nick", "ada"));

        var records = adapter.fetch(dataset("profiles", "_id"), id.toHexString()).toList();

        assertThat(records).singleElement().satisfies(record -> assertThat(record.get("nick")).isEqualTo("ada"));
    }

    @Test
    void presentsIdentifiersAsTextAndKeepsNestedStructures() {
        var id = new ObjectId();
        database.getCollection("profiles").insertOne(new Document("_id", id).append("userId", "42")
                .append("address", new Document("city", "London"))
                .append("tags", List.of("vip", new Document("level", 2)))
                .append("balance", new Decimal128(new BigDecimal("12.50")))
                .append("middleName", null));

        var record = adapter.fetch(dataset("profiles", "userId"), "42").findFirst().orElseThrow();

        assertThat(record.get("_id")).isEqualTo(id.toHexString());
        assertThat(record.get("address")).isEqualTo(Map.of("city", "London"));
        assertThat(record.get("tags")).isEqualTo(List.of("vip", Map.of("level", 2)));
        assertThat(record.get("balance")).isEqualTo(new BigDecimal("12.50"));
        assertThat(record.fields()).containsKey("middleName");
        assertThat(record.get("middleName")).isNull();
    }

    @Test
    void failsWithAnExceptionNamingTheDatasetWhenMongoIsUnreachable() {
        try (var unreachable = MongoClients.create("mongodb://localhost:1/?serverSelectionTimeoutMS=300")) {
            var failing = new MongoFetchAdapter("crm", unreachable.getDatabase("any"));

            assertThatThrownBy(() -> failing.fetch(dataset("notes", "customer"), "42"))
                    .isInstanceOf(FetchException.class).hasMessageContaining("data");
        }
    }
}
