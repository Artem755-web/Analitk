package com.example.Analitik.kafka.consumer;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class AnalitikNotificationsConsumer {

    @KafkaListener(
            topics = "analitik.notifications",
            groupId = "analitik-group",
            containerFactory = "stringKafkaListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, String> record) {
        try {
            System.out.println("Topic: " + record.topic());
            System.out.println("Partition: " + record.partition());
            System.out.println("Offset: " + record.offset());
            System.out.println("Key: " + record.key());
            System.out.println("Value: " + record.value());
        } catch (Exception e) {
            System.err.println("Processing failed: " + e.getMessage());
            throw e;
        }
    }
}