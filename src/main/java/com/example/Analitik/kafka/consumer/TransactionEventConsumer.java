
package com.example.Analitik.kafka.consumer;

import com.example.Analitik.kafka.event.TransactionCreatedEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class TransactionEventConsumer {

    @KafkaListener(
            topics = "analitik.transactions",
            groupId = "analitik-group",
            containerFactory = "transactionKafkaListenerContainerFactory"
    )
    public void consume(
            ConsumerRecord<String, TransactionCreatedEvent> record
    ) {
        try {
            TransactionCreatedEvent event = record.value();

            System.out.println("Topic: " + record.topic());
            System.out.println("Partition: " + record.partition());
            System.out.println("Offset: " + record.offset());
            System.out.println("Key: " + record.key());
            System.out.println("Transaction ID: " + event.transactionId());
            System.out.println("Company ID: " + event.companyId());
            System.out.println("Amount: " + event.amount());
            System.out.println("Currency: " + event.currency());
            System.out.println("Type: " + event.type());

        } catch (Exception e) {
            System.err.println("Processing failed: " + e.getMessage());
            throw e;
        }
    }
}
