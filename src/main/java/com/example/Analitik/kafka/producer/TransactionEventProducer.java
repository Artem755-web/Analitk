package com.example.Analitik.kafka.producer;

import com.example.Analitik.kafka.event.TransactionCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class TransactionEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String TOPIC = "analitik.transactions";

    public CompletableFuture<SendResult<String, Object>> send(
            TransactionCreatedEvent event
    ) {
        return kafkaTemplate.send(TOPIC, event);
    }

    public CompletableFuture<SendResult<String, Object>> sendWithKey(
            String key,
            TransactionCreatedEvent event
    ) {
        return kafkaTemplate.send(TOPIC, key, event);
    }

    public void sendWithCallback(String key, TransactionCreatedEvent event) {

        CompletableFuture<SendResult<String, Object>> future =
                kafkaTemplate.send(TOPIC, key, event);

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