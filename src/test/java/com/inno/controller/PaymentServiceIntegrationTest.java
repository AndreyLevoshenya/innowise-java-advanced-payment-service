package com.inno.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.inno.repository.PaymentRepository;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
@Import(PaymentServiceIntegrationTest.TestSecurityConfig.class)
class PaymentServiceIntegrationTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:7.0"));
    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:3.8.0"));
    private static final String TOPIC = "CREATE_PAYMENT";
    private static final UUID USER_ID = UUID.fromString("7a58b7b8-39f7-4e75-8f14-0d1bb3a7a101");
    private static final UUID OTHER_USER_ID = UUID.fromString("7a58b7b8-39f7-4e75-8f14-0d1bb3a7a102");
    private static final WireMockServer WIREMOCK = new WireMockServer(options().dynamicPort());

    static {
        WIREMOCK.start();
    }

    @LocalServerPort
    private int port;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private ObjectMapper objectMapper;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", MONGO::getReplicaSetUrl);
        registry.add("spring.data.mongodb.uuid-representation", () -> "standard");
        registry.add("spring.liquibase.enabled", () -> "false");
        registry.add("app.liquibase.enabled", () -> "false");
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("app.kafka.topics.payment-created", () -> TOPIC);
        registry.add("random-number.api.base-url", WIREMOCK::baseUrl);
    }

    @AfterAll
    static void stopWireMock() {
        WIREMOCK.stop();
    }

    private static void stubRandomNumber(int number) {
        WIREMOCK.stubFor(get(urlPathEqualTo("/integers/"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "text/plain")
                        .withBody(Integer.toString(number))));
    }

    private static Map<String, Object> paymentRequest(long orderId, UUID requestUserId, String amount) {
        return Map.of(
                "orderId", orderId,
                "userId", requestUserId,
                "paymentAmount", new BigDecimal(amount)
        );
    }

    private static com.inno.repository.model.Payment payment(
            long orderId, UUID userId, String status, String amount
    ) {
        return payment(orderId, userId, status, amount, Instant.parse("2026-12-10T12:00:00Z"));
    }

    private static com.inno.repository.model.Payment payment(
            long orderId, UUID userId, String status, String amount, Instant timestamp
    ) {
        return new com.inno.repository.model.Payment(
                null, orderId, userId, status, timestamp, new BigDecimal(amount)
        );
    }

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        WIREMOCK.resetAll();
    }

    @Test
    void createPayment_shouldPersistPaymentAndPublishKafkaEvent_whenRandomNumberIsEven() throws Exception {
        stubRandomNumber(42);

        String response = given()
                .port(port)
                .auth().oauth2("user-token")
                .contentType("application/json")
                .body(paymentRequest(501L, OTHER_USER_ID, "125.50"))
                .when()
                .post("/api/v1/payments")
                .then()
                .statusCode(201)
                .body("orderId", equalTo(501))
                .body("userId", equalTo(USER_ID.toString()))
                .body("status", equalTo("SUCCESS"))
                .body("paymentAmount", equalTo(125.50F))
                .extract().asString();

        JsonNode paymentJson = objectMapper.readTree(response);
        String paymentId = paymentJson.get("id").asText();

        var stored = paymentRepository.findById(paymentId).orElseThrow();
        assertEquals(USER_ID, stored.getUserId(), "userId must come from JWT, not request DTO");
        assertEquals("SUCCESS", stored.getStatus());
        assertEquals(new BigDecimal("125.50"), stored.getPaymentAmount());

        JsonNode event = consumePaymentEvent(paymentId);
        assertEquals(paymentId, event.get("paymentId").asText());
        assertEquals(501L, event.get("orderId").asLong());
        assertEquals(USER_ID.toString(), event.get("userId").asText());
        assertEquals("SUCCESS", event.get("status").asText());
    }

    @Test
    void createPayment_shouldSaveFailedStatusAndPublishFailedEvent_whenRandomNumberIsOdd() throws Exception {
        stubRandomNumber(41);

        String response = given()
                .port(port)
                .auth().oauth2("user-token")
                .contentType("application/json")
                .body(paymentRequest(502L, OTHER_USER_ID, "70.00"))
                .when()
                .post("/api/v1/payments")
                .then()
                .statusCode(201)
                .body("status", equalTo("FAILED"))
                .extract().asString();

        String paymentId = objectMapper.readTree(response).get("id").asText();
        assertEquals("FAILED", paymentRepository.findById(paymentId).orElseThrow().getStatus());

        JsonNode event = consumePaymentEvent(paymentId);
        assertEquals(paymentId, event.get("paymentId").asText());
        assertEquals("FAILED", event.get("status").asText());
    }

    @Test
    void createPayment_shouldRejectInvalidRequest() {
        given()
                .port(port)
                .auth().oauth2("user-token")
                .contentType("application/json")
                .body("""
                        {"orderId":0,"paymentAmount":0}
                        """)
                .when()
                .post("/api/v1/payments")
                .then()
                .statusCode(400);

        assertEquals(0, paymentRepository.count());
    }

    @Test
    void getMyPayments_shouldReturnOnlyPaymentsBelongingToAuthenticatedUser() {
        stubRandomNumber(42);
        paymentRepository.save(payment(601L, USER_ID, "SUCCESS", "10.00"));
        paymentRepository.save(payment(602L, OTHER_USER_ID, "SUCCESS", "20.00"));

        given()
                .port(port)
                .auth().oauth2("user-token")
                .queryParam("status", "SUCCESS")
                .when()
                .get("/api/v1/payments/me")
                .then()
                .statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].orderId", equalTo(601));
    }

    @Test
    void getMyPaymentsTotal_shouldSumOnlySuccessfulPaymentsInsideInclusiveDateRange() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-31T23:59:59Z");
        paymentRepository.save(payment(701L, USER_ID, "SUCCESS", "10.25", Instant.parse("2026-12-10T10:00:00Z")));
        paymentRepository.save(payment(702L, USER_ID, "FAILED", "50.00", Instant.parse("2026-12-11T10:00:00Z")));
        paymentRepository.save(payment(703L, OTHER_USER_ID, "SUCCESS", "100.00", Instant.parse("2026-12-12T10:00:00Z")));

        given()
                .port(port)
                .auth().oauth2("user-token")
                .queryParam("from", from.toString())
                .queryParam("to", to.toString())
                .when()
                .get("/api/v1/payments/me/total")
                .then()
                .statusCode(200)
                .body(equalTo(10.25F));
    }

    @Test
    void adminCanReadPaymentsForAnyUser_butRegularUserCannotUseAdminEndpoint() {
        paymentRepository.save(payment(801L, OTHER_USER_ID, "SUCCESS", "15.00"));

        given()
                .port(port)
                .auth().oauth2("user-token")
                .queryParam("userId", OTHER_USER_ID)
                .when()
                .get("/api/v1/payments")
                .then()
                .statusCode(403);

        given()
                .port(port)
                .auth().oauth2("admin-token")
                .queryParam("userId", OTHER_USER_ID)
                .when()
                .get("/api/v1/payments")
                .then()
                .statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].userId", equalTo(OTHER_USER_ID.toString()));
    }

    private JsonNode consumePaymentEvent(String expectedPaymentId) throws Exception {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "payment-it-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of(TOPIC));
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (System.nanoTime() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(300))) {
                    JsonNode event = objectMapper.readTree(record.value());
                    if (expectedPaymentId.equals(event.path("paymentId").asText())) {
                        return event;
                    }
                }
            }
        }
        fail("No CREATE_PAYMENT event was received from Kafka within 15 seconds");
        return objectMapper.createObjectNode();
    }

    @TestConfiguration
    @Profile("test")
    @EnableMethodSecurity
    static class TestSecurityConfig {

        @Bean
        JwtDecoder testJwtDecoder() {
            return token -> {
                boolean admin = "admin-token".equals(token);
                return Jwt.withTokenValue(token)
                        .header("alg", "none")
                        .claim("userId", admin ? OTHER_USER_ID.toString() : USER_ID.toString())
                        .claim("authorities", admin ? List.of("ADMIN") : List.of("USER"))
                        .build();
            };
        }

        @Bean
        JwtAuthenticationConverter testJwtAuthenticationConverter() {
            JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
            authorities.setAuthoritiesClaimName("authorities");
            authorities.setAuthorityPrefix("");
            JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
            converter.setJwtGrantedAuthoritiesConverter(authorities);
            return converter;
        }

        @Bean
        SecurityFilterChain testSecurityFilterChain(
                HttpSecurity http,
                JwtAuthenticationConverter testJwtAuthenticationConverter
        ) throws Exception {
            return http
                    .csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .oauth2ResourceServer(oauth -> oauth.jwt(jwt ->
                            jwt.jwtAuthenticationConverter(testJwtAuthenticationConverter)))
                    .build();
        }
    }
}
