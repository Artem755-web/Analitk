package com.example.Analitik.kafka.producer;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class AnalitikNotifications {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String TOPIC = "analitik.notifications";

    public CompletableFuture<SendResult<String, Object>> send(String message) {
        return kafkaTemplate.send(TOPIC, message);
    }

    public CompletableFuture<SendResult<String, Object>> sendWithKey(
            String key,
            String message
    ) {
        return kafkaTemplate.send(TOPIC, key, message);
    }

    public void sendWithCallback(String key, String message) {

        CompletableFuture<SendResult<String, Object>> future =
                kafkaTemplate.send(TOPIC, key, message);

        future.whenComplete((result, exception) -> {

            if (exception != null) {
                System.err.println("Kafka sending failed: " + exception.getMessage());
                return;
            }

            System.out.println("Message sent successfully");
            System.out.println("Topic: " + result.getRecordMetadata().topic());
            System.out.println("Partition: " + result.getRecordMetadata().partition());
            System.out.println("Offset: " + result.getRecordMetadata().offset());
        });
    }

    public void flush() {
        kafkaTemplate.flush();
    }
}