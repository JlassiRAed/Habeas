package dev.gdprexport.export.infra.in.config;

import dev.gdprexport.export.domain.Category;
import dev.gdprexport.export.domain.DatasetSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExportConfigurationParserTest {

    private static final String SHOP = """
            sources:
              - name: shop
                type: postgres
                connection:
                  url: jdbc:postgresql://${SHOP_HOST}/shop
                  password: ${SHOP_PASSWORD}
            categories:
              - name: profile
                label: Your profile
                dataset:
                  source: shop
                  entity: customers
                  match: id
                  exclude: [password_hash]
                  alias:
                    email: email address
                  children:
                    - name: orders
                      entity: orders
                      match: customer_id
                      parent: id
                      children:
                        - name: items
                          entity: order_items
                          match: order_id
                          parent: id
            """;

    private final Map<String, String> environment = Map.of("SHOP_HOST", "db.internal:5432", "SHOP_PASSWORD", "s3cr$t");
    private static ExportConfigurationParser parser(Map<String, String> variables) {
        return new ExportConfigurationParser(variables::get);
    }

    private final ExportConfigurationParser parser = new ExportConfigurationParser(environment::get);

    @Test
    void readsTheSourcesWithTheirResolvedConnectionSettings() {
        ExportConfiguration configuration = parser.parse(SHOP);

        assertThat(configuration.sources()).singleElement().satisfies(source -> {
            assertThat(source.name()).isEqualTo("shop");
            assertThat(source.type()).isEqualTo("postgres");
            assertThat(source.connection()).containsEntry("url", "jdbc:postgresql://db.internal:5432/shop")
                    .containsEntry("password", "s3cr$t");
        });
    }

    @Test
    void buildsTheCategoryAndItsRootDatasetNamedAfterIt() {
        Category profile = parser.parse(SHOP).definition().categories().getFirst();

        assertThat(profile.name()).isEqualTo("profile");
        assertThat(profile.label()).isEqualTo("Your profile");
        assertThat(profile.root().name()).isEqualTo("profile");
        assertThat(profile.root().entity()).isEqualTo("customers");
        assertThat(profile.root().matchField()).isEqualTo("id");
        assertThat(profile.root().excluded()).containsExactly("password_hash");
        assertThat(profile.root().aliases()).containsEntry("email", "email address");
    }

    @Test
    void buildsNestedChildrenThatInheritTheirParentsSource() {
        DatasetSpec orders = parser.parse(SHOP).definition().categories().getFirst().root().children().getFirst();
        DatasetSpec items = orders.children().getFirst();

        assertThat(orders.name()).isEqualTo("orders");
        assertThat(orders.source()).isEqualTo("shop");
        assertThat(orders.parentField()).isEqualTo("id");
        assertThat(items.name()).isEqualTo("items");
        assertThat(items.source()).isEqualTo("shop");
        assertThat(items.matchField()).isEqualTo("order_id");
    }

    @Test
    void aChildCanReadFromAnotherDeclaredSource() {
        String yaml = """
                sources:
                  - {name: shop, type: postgres}
                  - {name: docs, type: mongodb}
                categories:
                  - name: profile
                    label: Profile
                    dataset:
                      source: shop
                      entity: customers
                      match: id
                      children:
                        - {name: notes, source: docs, entity: notes, match: customer, parent: id}
                """;

        DatasetSpec notes = parser.parse(yaml).definition().categories().getFirst().root().children().getFirst();

        assertThat(notes.source()).isEqualTo("docs");
    }

    @Test
    void reportsAMissingEnvironmentVariableWithoutPrintingAnySecret() {
        ExportConfigurationParser withoutPassword = new ExportConfigurationParser(Map.of("SHOP_HOST", "db")::get);

        assertThatThrownBy(() -> withoutPassword.parse(SHOP))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("source 'shop'")
                .hasMessageContaining("'SHOP_PASSWORD' is not set");
    }

    @Test
    void reportsAnEmptyConnectionSetting() {
        String yaml = """
                sources:
                  - name: shop
                    type: postgres
                    connection:
                      url:
                categories: []
                """;

        assertThatThrownBy(() -> parser.parse(yaml))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("connection setting 'url' has no value");
    }

    private static final String ENCRYPTED = """
            sources:
              - name: shop
                type: postgres
            decryptors:
              - name: app-key
                type: aes-gcm
                settings:
                  key: ${APP_KEY}
            categories:
              - name: profile
                label: Your profile
                dataset:
                  source: shop
                  entity: customers
                  match: id
                  decrypt:
                    national_id: app-key
            """;

    @Test
    void readsDecryptorsResolvingEnvironmentVariablesInTheirSettings() {
        ExportConfiguration configuration = parser(Map.of("APP_KEY", "c2VjcmV0")).parse(ENCRYPTED);

        assertThat(configuration.decryptors()).singleElement().satisfies(decryptor -> {
            assertThat(decryptor.name()).isEqualTo("app-key");
            assertThat(decryptor.type()).isEqualTo("aes-gcm");
            assertThat(decryptor.settings()).containsEntry("key", "c2VjcmV0");
        });
    }

    @Test
    void attachesTheDecryptorToTheFieldsOfTheDataset() {
        DatasetSpec profile = parser(Map.of("APP_KEY", "x")).parse(ENCRYPTED).definition().categories().getFirst().root();

        assertThat(profile.decrypted()).containsEntry("national_id", "app-key");
    }

    @Test
    void rejectsADatasetThatUsesAnUndeclaredDecryptor() {
        String yaml = ENCRYPTED.replace("national_id: app-key", "national_id: other-key");

        assertThatThrownBy(() -> parser(Map.of("APP_KEY", "x")).parse(yaml))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("other-key").hasMessageContaining("app-key");
    }

    @Test
    void rejectsDuplicateDecryptorNames() {
        String yaml = ENCRYPTED.replace("categories:", "  - name: app-key\n    type: aes-gcm\ncategories:");

        assertThatThrownBy(() -> parser(Map.of("APP_KEY", "x")).parse(yaml))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("decryptor names must be unique");
    }

    @Test
    void namesTheMissingVariableWithoutPrintingAnySecret() {
        assertThatThrownBy(() -> parser(Map.of()).parse(ENCRYPTED))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("APP_KEY").hasMessageContaining("decryptor 'app-key'");
    }

    @Test
    void rejectsADatasetThatUsesAnUndeclaredSource() {
        String yaml = SHOP.replace("source: shop", "source: warehouse");

        assertThatThrownBy(() -> parser.parse(yaml))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("unknown source(s): warehouse")
                .hasMessageContaining("declared sources: shop");
    }

    @Test
    void rejectsDuplicateSourceNames() {
        String yaml = """
                sources:
                  - {name: shop, type: postgres}
                  - {name: shop, type: mongodb}
                categories: []
                """;

        assertThatThrownBy(() -> parser.parse(yaml)).hasMessageContaining("source names must be unique");
    }

    @Test
    void rejectsASourceWithoutAType() {
        assertThatThrownBy(() -> parser.parse("sources:\n  - name: shop\ncategories: []\n"))
                .hasMessageContaining("source 'shop'")
                .hasMessageContaining("needs a type");
    }

    @Test
    void rejectsAMisspelledKeyInsteadOfIgnoringIt() {
        String yaml = SHOP.replace("exclude:", "exlude:");

        assertThatThrownBy(() -> parser.parse(yaml))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("exlude");
    }

    @Test
    void rejectsADuplicatedKey() {
        String yaml = SHOP.replace("label: Your profile", "label: Your profile\n    label: Again");

        assertThatThrownBy(() -> parser.parse(yaml)).isInstanceOf(InvalidExportConfigurationException.class);
    }

    @Test
    void rejectsMalformedYaml() {
        assertThatThrownBy(() -> parser.parse("sources: [unclosed"))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageStartingWith("invalid configuration");
    }

    @Test
    void namesTheCategoryWhenItsLabelIsMissing() {
        String yaml = SHOP.replace("    label: Your profile\n", "");

        assertThatThrownBy(() -> parser.parse(yaml))
                .hasMessageContaining("category 'profile'")
                .hasMessageContaining("label");
    }

    @Test
    void namesTheCategoryWhenAChildHasNoParentField() {
        String yaml = SHOP.replace("          parent: id\n          children:", "          children:");

        assertThatThrownBy(() -> parser.parse(yaml))
                .hasMessageContaining("category 'profile'")
                .hasMessageContaining("parent field");
    }

    @Test
    void rejectsACategoryWithoutADataset() {
        String yaml = "sources: []\ncategories:\n  - name: profile\n    label: Profile\n";

        assertThatThrownBy(() -> parser.parse(yaml))
                .hasMessageContaining("category 'profile'")
                .hasMessageContaining("needs a dataset");
    }

    @Test
    void rejectsAnExportWithoutCategories() {
        assertThatThrownBy(() -> parser.parse("sources: []\n"))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessageContaining("at least one category");
    }

    @Test
    void readsTheConfigurationFromAFile(@TempDir Path directory) throws IOException {
        Path file = Files.writeString(directory.resolve("export.yml"), SHOP);

        assertThat(parser.parse(file).definition().categoryNames()).containsExactly("profile");
    }

    @Test
    void reportsAnUnreadableFileWithoutItsFullPath(@TempDir Path directory) {
        assertThatThrownBy(() -> parser.parse(directory.resolve("missing.yml")))
                .isInstanceOf(InvalidExportConfigurationException.class)
                .hasMessage("cannot read configuration file missing.yml");
    }
}
