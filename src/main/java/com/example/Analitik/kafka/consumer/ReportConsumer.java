
package com.example.Analitik.kafka.consumer;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class ReportConsumer {

    @KafkaListener(
            topics = "analitik.reports",
            groupId = "analitik-group",
            containerFactory = "stringKafkaListenerContainerFactory"
    )
    public void consume(String message) {
        System.out.println("Report: " + message);
    }
}
