package com.example.poc.hub.audit;

import com.example.poc.hub.config.HubProperties;
import com.example.poc.hub.error.AuditPublishException;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class AuditPublisher {

  private static final Duration PUBLISH_TIMEOUT = Duration.ofSeconds(10);

  private final KafkaTemplate<String, AuditRecord> kafkaTemplate;
  private final HubProperties properties;

  public Mono<Void> publish(AuditRecord record) {
    String topic = properties.getAudit().getTopic();
    return Mono.fromFuture(
            () -> kafkaTemplate.send(topic, record.getCorrelationId().toString(), record))
        .timeout(PUBLISH_TIMEOUT)
        .onErrorMap(
            e -> !(e instanceof AuditPublishException),
            e -> new AuditPublishException("Failed to publish audit response to Kafka", e))
        .then();
  }
}
