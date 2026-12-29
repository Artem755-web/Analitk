package com.example.Analitik.kafka.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.TopicDescription;

import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaTopicManagementService {

    private final KafkaAdmin kafkaAdmin;

    // 1. Створення одного Topic
    public void createTopic(String topicName,
                            int partitions,
                            short replicationFactor) {

        NewTopic newTopic = new NewTopic(
                topicName,
                partitions,
                replicationFactor
        );

        try (AdminClient adminClient =
                     AdminClient.create(kafkaAdmin.getConfigurationProperties())) {

            adminClient.createTopics(List.of(newTopic))
                    .all()
                    .get();

            log.info("Kafka Topic created: {}", topicName);

        } catch (Exception exception) {
            log.error("Failed to create topic: {}", topicName, exception);
            throw new RuntimeException(exception);
        }
    }

    // 2. Видалення Topic
    public void deleteTopic(String topicName) {

        try (AdminClient adminClient =
                     AdminClient.create(kafkaAdmin.getConfigurationProperties())) {

            adminClient.deleteTopics(List.of(topicName))
                    .all()
                    .get();

            log.info("Kafka Topic deleted: {}", topicName);

        } catch (Exception exception) {
            log.error("Failed to delete topic: {}", topicName, exception);
            throw new RuntimeException(exception);
        }
    }

    // 3. Перевірка існування Topic
    public boolean topicExists(String topicName) {

        try (AdminClient adminClient =
                     AdminClient.create(kafkaAdmin.getConfigurationProperties())) {

            Set<String> topics = adminClient.listTopics()
                    .names()
                    .get();

            return topics.contains(topicName);

        } catch (Exception exception) {
            log.error("Failed to check topic: {}", topicName, exception);
            throw new RuntimeException(exception);
        }
    }

    // 4. Отримання всіх Topics
    public List<String> getTopicNames() {

        try (AdminClient adminClient =
                     AdminClient.create(kafkaAdmin.getConfigurationProperties())) {

            return adminClient.listTopics()
                    .names()
                    .get()
                    .stream()
                    .toList();

        } catch (Exception exception) {
            log.error("Failed to retrieve topics", exception);
            throw new RuntimeException(exception);
        }
    }

    // 5. Масове створення Topics
    public void createTopics(List<NewTopic> topics) {

        try (AdminClient adminClient =
                     AdminClient.create(kafkaAdmin.getConfigurationProperties())) {

            adminClient.createTopics(topics)
                    .all()
                    .get();

            log.info("Kafka Topics created successfully");

        } catch (Exception exception) {
            log.error("Failed to create topics", exception);
            throw new RuntimeException(exception);
        }
    }

    // 6. Отримання інформації про Topic
    public TopicDescription describeTopic(String topicName) {

        try (AdminClient adminClient =
                     AdminClient.create(kafkaAdmin.getConfigurationProperties())) {

            Map<String, TopicDescription> descriptions =
                    adminClient.describeTopics(List.of(topicName))
                            .allTopicNames()
                            .get();

            return descriptions.get(topicName);

        } catch (Exception exception) {
            log.error("Failed to describe topic: {}", topicName, exception);
            throw new RuntimeException(exception);
        }
    }
}