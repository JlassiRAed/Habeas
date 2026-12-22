package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatasetSpecTest {

    @Test
    void builderAssemblesAllAttributes() {
        DatasetSpec orders = DatasetSpec.named("orders").source("db").entity("orders").matchField("user_id")
                .exclude("internal_note").decrypt("card", "app-key").alias("total_cents", "total")
                .child(DatasetSpec.named("items").source("db").entity("order_items").matchField("order_id")
                        .parentField("id").build())
                .build();

        assertThat(orders.excluded()).containsExactly("internal_note");
        assertThat(orders.decrypted()).containsEntry("card", "app-key");
        assertThat(orders.aliases()).containsEntry("total_cents", "total");
        assertThat(orders.children()).extracting(DatasetSpec::name).containsExactly("items");
        assertThat(orders.parentField()).isNull();
    }

    @Test
    void builderRejectsMissingSource() {
        assertThatThrownBy(() -> DatasetSpec.named("orders").entity("orders").matchField("user_id").build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("source");
    }

    @Test
    void childWithoutParentFieldIsRejected() {
        DatasetSpec orphan = Fixtures.dataset("items");

        assertThatThrownBy(() -> DatasetSpec.named("orders").source("db").entity("orders").matchField("user_id")
                .child(orphan).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("parent field");
    }
}
