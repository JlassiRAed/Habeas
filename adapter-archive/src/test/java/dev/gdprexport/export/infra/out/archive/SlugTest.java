package dev.gdprexport.export.infra.out.archive;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlugTest {

    @Test
    void lowercasesAndJoinsWordsWithDashes() {
        assertThat(Slug.of("Order History")).isEqualTo("order-history");
    }

    @Test
    void removesAccents() {
        assertThat(Slug.of("Données personnelles")).isEqualTo("donnees-personnelles");
    }

    @Test
    void neverProducesPathSeparatorsOrEdgeDashes() {
        assertThat(Slug.of("../Profile / Settings!")).isEqualTo("profile-settings");
    }

    @Test
    void fallsBackWhenNothingUsableRemains() {
        assertThat(Slug.of("???")).isEqualTo("data");
    }
}
