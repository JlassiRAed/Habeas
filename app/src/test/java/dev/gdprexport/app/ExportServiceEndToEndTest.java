package dev.gdprexport.app;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.azure.AzuriteContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class ExportServiceEndToEndTest {

    private static final String API_KEY = "test-api-key";
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");
    private static final AzuriteContainer AZURITE =
            new AzuriteContainer("mcr.microsoft.com/azure-storage/azurite:3.38.0");
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @TempDir
    static Path workDir;

    private static ConfigurableApplicationContext application;
    private static String baseUrl;

    @BeforeAll
    static void startService() throws Exception {
        POSTGRES.start();
        AZURITE.start();
        seedShop();
        Path config = workDir.resolveSibling("export-" + System.nanoTime() + ".yml");
        Files.writeString(config, """
                sources:
                  - name: shop
                    type: postgres
                    connection:
                      url: %s
                      username: %s
                      password: %s
                categories:
                  - name: profile
                    label: Your profile
                    dataset:
                      source: shop
                      entity: customers
                      match: id
                      exclude: [password_hash]
                      alias: {email: email_address}
                      children:
                        - name: orders
                          entity: orders
                          match: customer_id
                          parent: id
                """.formatted(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));

        Map<String, Object> settings = new HashMap<>();
        settings.put("server.port", "0");
        settings.put("spring.datasource.url", POSTGRES.getJdbcUrl());
        settings.put("spring.datasource.username", POSTGRES.getUsername());
        settings.put("spring.datasource.password", POSTGRES.getPassword());
        settings.put("export.config-file", config.toString());
        settings.put("export.api-key", API_KEY);
        settings.put("export.retention", "PT25S");
        settings.put("export.expiry-schedule", "*/5 * * * * *");
        settings.put("export.work-directory", workDir.toString());
        settings.put("export.azure.connection-string", AZURITE.getConnectionString());
        application = new SpringApplication(GdprExportApplication.class)
                .run(settings.entrySet().stream().map(e -> "--" + e.getKey() + "=" + e.getValue()).toArray(String[]::new));
        baseUrl = "http://localhost:" + application.getEnvironment().getProperty("local.server.port");
    }

    @AfterAll
    static void stopService() {
        if (application != null) {
            application.close();
        }
        AZURITE.stop();
        POSTGRES.stop();
    }

    @Test
    void rejectsRequestsWithoutTheApiKey() throws Exception {
        var response = HTTP.send(HttpRequest.newBuilder(URI.create(baseUrl + "/exports/any")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void exportsASubjectsDataIntoADownloadableArchiveInTheBackground() throws Exception {
        String exportId = requestExportOf("42");

        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> assertThat(get("/exports/" + exportId).body()).contains("COMPLETED"));

        var archive = HTTP.send(authorized("/exports/" + exportId + "/download").build(),
                HttpResponse.BodyHandlers.ofByteArray());
        Map<String, String> files = unzip(archive.body());

        assertThat(archive.statusCode()).isEqualTo(200);
        assertThat(files).containsKeys("manifest.json", "README.txt");
        String profile = files.entrySet().stream().filter(e -> e.getKey().endsWith("data.json"))
                .map(Map.Entry::getValue).findFirst().orElseThrow();
        assertThat(profile).contains("ada@example.org", "email_address", "Ada").contains("orders");
        assertThat(profile).doesNotContain("password_hash").doesNotContain("secret-hash");
        assertThat(String.join("", files.values())).doesNotContain("customers");
    }

    @Test
    void anArchiveIsDeletedOnceItsRetentionPassedAndTheDownloadIsGone() throws Exception {
        String exportId = requestExportOf("42");
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> assertThat(get("/exports/" + exportId).body()).contains("COMPLETED"));

        await().atMost(Duration.ofSeconds(90)).pollInterval(Duration.ofSeconds(1))
                .untilAsserted(() -> assertThat(get("/exports/" + exportId).body()).contains("EXPIRED"));

        assertThat(get("/exports/" + exportId + "/download").statusCode()).isEqualTo(410);
    }

    private static String requestExportOf(String subjectId) throws Exception {
        var response = HTTP.send(authorized("/exports").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"subjectId\":\"" + subjectId + "\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isBetween(200, 202);
        var matcher = Pattern.compile("\"exportId\"\\s*:\\s*\"([^\"]+)\"").matcher(response.body());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private static HttpResponse<String> get(String path) throws Exception {
        return HTTP.send(authorized(path).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpRequest.Builder authorized(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path)).header("X-Api-Key", API_KEY);
    }

    private static Map<String, String> unzip(byte[] zip) throws IOException {
        Map<String, String> files = new HashMap<>();
        try (var in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                files.put(entry.getName(), new String(in.readAllBytes()));
            }
        }
        return files;
    }

    private static void seedShop() throws Exception {
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE customers (id INT PRIMARY KEY, name TEXT, email TEXT, password_hash TEXT)");
            statement.execute("CREATE TABLE orders (id INT PRIMARY KEY, customer_id INT, total NUMERIC)");
            statement.execute("INSERT INTO customers VALUES (42, 'Ada', 'ada@example.org', 'secret-hash')");
            statement.execute("INSERT INTO orders VALUES (1, 42, 19.90), (2, 42, 5.00)");
        }
    }
}
