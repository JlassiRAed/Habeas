package dev.gdprexport.export.infra.out.jdbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqlIdentifierTest {

    @Test
    void quotesASimpleName() {
        assertThat(SqlIdentifier.quote("orders")).isEqualTo("\"orders\"");
    }

    @Test
    void quotesEachPartOfASchemaQualifiedName() {
        assertThat(SqlIdentifier.quote("shop.orders")).isEqualTo("\"shop\".\"orders\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "users; DROP TABLE users", "a\"b", "1users", "a.b.c", "us ers", "users--"})
    void rejectsNamesThatCouldBreakOutOfTheStatement(String name) {
        assertThatThrownBy(() -> SqlIdentifier.quote(name)).isInstanceOf(IllegalArgumentException.class);
    }
}
