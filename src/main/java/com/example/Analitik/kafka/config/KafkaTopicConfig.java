
package com.example.Analitik.kafka.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic transactionsTopic() {
        return TopicBuilder
                .name("analitik.transactions")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic reportTopic() {
        return TopicBuilder
                .name("analitik.reports")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic aiAnalysisTopic() {
        return TopicBuilder
                .name("analitik.ai.analysis")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic notificationsTopic() {
        return TopicBuilder
                .name("analitik.notifications")
                .partitions(3)
                .replicas(1)
                .build();
    }

    // Dead Letter Topic: messages that failed processing
    // after all retry attempts.
    @Bean
    public NewTopic deadLetterTopic() {
        return TopicBuilder
                .name("analitik.dlt")
                .partitions(3)
                .replicas(1)
                .build();
    }
}
