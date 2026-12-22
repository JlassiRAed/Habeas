package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.DecryptValuePort;
import dev.gdprexport.export.port.out.FetchDatasetPort;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatasetExtractorTest {

    private final FetchDatasetPort database = mock(FetchDatasetPort.class);
    private final FetchDatasetPort documents = mock(FetchDatasetPort.class);
    private final DecryptValuePort decryptor = mock(DecryptValuePort.class);
    private final DatasetExtractor extractor = new DatasetExtractor(List.of(database, documents), List.of(decryptor));

    @Test
    void fetchesRootRecordsWithTheGivenKey() {
        DatasetSpec profile = Fixtures.dataset("profile");
        supportsSource(database, "db");
        when(database.fetch(profile, "user-1")).thenAnswer(call -> Stream.of(Fixtures.row("name", "Ada")));

        assertThat(extractor.extract(profile, "user-1").toList())
                .extracting(record -> record.get("name")).containsExactly("Ada");
    }

    @Test
    void nestsChildRecordsUsingTheParentField() {
        DatasetSpec items = DatasetSpec.named("items").source("db").entity("items").matchField("order_id")
                .parentField("id").build();
        DatasetSpec orders = DatasetSpec.named("orders").source("db").entity("orders").matchField("user_id")
                .child(items).build();
        supportsSource(database, "db");
        when(database.fetch(orders, "user-1")).thenAnswer(call -> Stream.of(Fixtures.row("id", 10)));
        when(database.fetch(items, 10)).thenAnswer(call -> Stream.of(Fixtures.row("sku", "book")));

        List<DataRecord> result = extractor.extract(orders, "user-1").toList();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().children().get("items"))
                .extracting(record -> record.get("sku")).containsExactly("book");
    }

    @Test
    void presentsRecordsAfterChildrenWereResolvedOnRawFields() {
        DatasetSpec items = DatasetSpec.named("items").source("db").entity("items").matchField("order_id")
                .parentField("id").build();
        DatasetSpec orders = DatasetSpec.named("orders").source("db").entity("orders").matchField("user_id")
                .exclude("id").alias("total_cents", "total").child(items).build();
        supportsSource(database, "db");
        when(database.fetch(orders, "user-1")).thenAnswer(call ->
                Stream.of(DataRecord.of(Map.of("id", 10, "total_cents", 500))));
        when(database.fetch(items, 10)).thenAnswer(call -> Stream.of(Fixtures.row("sku", "book")));

        DataRecord order = extractor.extract(orders, "user-1").findFirst().orElseThrow();

        assertThat(order.fields()).containsOnlyKeys("total").containsEntry("total", 500);
        assertThat(order.children()).containsKey("items");
    }

    @Test
    void picksTheFetcherThatSupportsTheSource() {
        DatasetSpec messages = DatasetSpec.named("messages").source("docs").entity("messages")
                .matchField("sender").build();
        supportsSource(documents, "docs");
        when(documents.fetch(messages, "user-1")).thenAnswer(call -> Stream.of(Fixtures.row("body", "hi")));

        assertThat(extractor.extract(messages, "user-1").toList()).hasSize(1);
    }

    @Test
    void failsWhenNoFetcherSupportsTheSource() {
        assertThatThrownBy(() -> extractor.extract(Fixtures.dataset("profile"), "user-1"))
                .isInstanceOf(UnknownSourceException.class)
                .hasMessageContaining("db");
    }

    @Test
    void decryptsTheConfiguredFieldsWithTheNamedDecryptor() {
        DatasetSpec profile = DatasetSpec.named("profile").source("db").entity("profile").matchField("id")
                .decrypt("ssn", "app-key").build();
        supportsSource(database, "db");
        when(decryptor.supports("app-key")).thenReturn(true);
        when(decryptor.decrypt("cipher")).thenReturn("plain");
        when(database.fetch(profile, "user-1")).thenAnswer(call ->
                Stream.of(Fixtures.row("ssn", "cipher"), Fixtures.row("name", "Ada")));

        List<DataRecord> records = extractor.extract(profile, "user-1").toList();

        assertThat(records.getFirst().get("ssn")).isEqualTo("plain");
        assertThat(records.get(1).fields()).containsOnlyKeys("name");
    }

    @Test
    void leavesANullEncryptedFieldAsNull() {
        DatasetSpec profile = DatasetSpec.named("profile").source("db").entity("profile").matchField("id")
                .decrypt("ssn", "app-key").build();
        supportsSource(database, "db");
        when(decryptor.supports("app-key")).thenReturn(true);
        when(database.fetch(profile, "user-1")).thenAnswer(call -> Stream.of(DataRecord.of(java.util.Collections.singletonMap("ssn", null))));

        assertThat(extractor.extract(profile, "user-1").findFirst().orElseThrow().fields()).containsEntry("ssn", null);
        verify(decryptor, never()).decrypt(any());
    }

    @Test
    void decryptsFieldsOfChildRecordsToo() {
        DatasetSpec cards = DatasetSpec.named("cards").source("db").entity("cards").matchField("user_id")
                .parentField("id").decrypt("number", "app-key").build();
        DatasetSpec profile = DatasetSpec.named("profile").source("db").entity("profile").matchField("id")
                .child(cards).build();
        supportsSource(database, "db");
        when(decryptor.supports("app-key")).thenReturn(true);
        when(decryptor.decrypt("cipher")).thenReturn("4111");
        when(database.fetch(profile, "user-1")).thenAnswer(call -> Stream.of(Fixtures.row("id", 1)));
        when(database.fetch(cards, 1)).thenAnswer(call -> Stream.of(Fixtures.row("number", "cipher")));

        DataRecord record = extractor.extract(profile, "user-1").findFirst().orElseThrow();

        assertThat(record.children().get("cards")).singleElement()
                .satisfies(card -> assertThat(card.get("number")).isEqualTo("4111"));
    }

    @Test
    void failsWhenNoDecryptorHasTheConfiguredName() {
        DatasetSpec profile = DatasetSpec.named("profile").source("db").entity("profile").matchField("id")
                .decrypt("ssn", "missing").build();
        supportsSource(database, "db");
        when(database.fetch(profile, "user-1")).thenAnswer(call -> Stream.of(Fixtures.row("ssn", "cipher")));

        assertThatThrownBy(() -> extractor.extract(profile, "user-1").toList())
                .isInstanceOf(UnknownDecryptorException.class)
                .hasMessageContaining("missing");
    }

    private static void supportsSource(FetchDatasetPort port, String source) {
        when(port.supports(source)).thenReturn(true);
    }
}
