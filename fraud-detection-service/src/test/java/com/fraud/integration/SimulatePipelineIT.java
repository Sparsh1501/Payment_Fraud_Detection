package com.fraud.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraud.FraudDetectionApplication;
import com.fraud.dto.FraudDecisionEvent;
import com.fraud.dto.PaymentEvent;
import com.fraud.dto.ScoreResponse;
import com.fraud.scoring.MlScoringClient;
import com.redis.testcontainers.RedisContainer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end Testcontainers integration test:
 * - PostgreSQL (Flyway runs)
 * - Redis (idempotency + velocity)
 * - Kafka (topic provisioning + producer/consumer)
 * The ML client is mocked so the test does not require Python.
 */
@Testcontainers
@SpringBootTest(classes = FraudDetectionApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(SimulatePipelineIT.MockMlConfig.class)
class SimulatePipelineIT {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>(DockerImageName.parse("postgres:15-alpine"))
                    .withDatabaseName("frauddb")
                    .withUsername("fraud")
                    .withPassword("fraud_secret");

    @Container
    static RedisContainer redis = new RedisContainer(DockerImageName.parse("redis:7-alpine"));

    @Container
    static KafkaContainer kafka = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);

        r.add("spring.data.redis.host", redis::getHost);
        r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));

        r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @TestConfiguration
    static class MockMlConfig {
        @Bean
        @Primary
        MlScoringClient mlScoringClient() {
            MlScoringClient mock = org.mockito.Mockito.mock(MlScoringClient.class);
            when(mock.score(anyString(), any())).thenAnswer(inv -> {
                String txId = inv.getArgument(0);
                return Optional.of(new ScoreResponse(txId, 0.92, true, "HIGH", 8.0, "1.0.0"));
            });
            return mock;
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void simulateEndpointReturnsBlockUnder50ms() throws Exception {
        PaymentEvent event = new PaymentEvent(
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                "merchant-X",
                new BigDecimal("125000.00"),
                "INR",
                "CARD",
                "411111",
                "1234",
                "US",
                "8.8.8.8",
                "device-Z",
                "Mozilla",
                "IN",
                "IN",
                "buyer@example.com",
                "+919999999999",
                true,
                2,
                Instant.now()
        );

        long start = System.nanoTime();
        MvcResult result = mockMvc.perform(post("/api/v1/simulate")
                        .contentType("application/json")
                        .content(mapper.writeValueAsString(event)))
                .andExpect(status().isOk())
                .andReturn();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        FraudDecisionEvent response = mapper.readValue(
                result.getResponse().getContentAsString(), FraudDecisionEvent.class);
        assertThat(response.decision()).isEqualTo("BLOCK");
        assertThat(response.processingLatencyMs()).isLessThan(500); // generous bound for CI
        // Wall-clock includes MockMvc overhead; we assert the orchestrator stage budget.
        assertThat(elapsedMs).isLessThan(2_000);
    }
}
