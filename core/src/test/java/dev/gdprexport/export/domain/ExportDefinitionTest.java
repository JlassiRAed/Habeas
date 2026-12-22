package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExportDefinitionTest {

    @Test
    void exposesCategoryNames() {
        assertThat(Fixtures.definition("profile", "orders").categoryNames()).containsExactlyInAnyOrder("profile", "orders");
    }

    @Test
    void rejectsEmptyDefinition() {
        assertThatThrownBy(() -> new ExportDefinition(List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsDuplicateCategoryNames() {
        assertThatThrownBy(() -> Fixtures.definition("profile", "profile"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unique");
    }

    @Test
    void categoryRequiresNameAndLabel() {
        assertThatThrownBy(() -> new Category("", "Profile", Fixtures.dataset("profile")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
