package com.ecommerce.notification.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic notificationSentTopic() {
        return TopicBuilder.name("notification.sent.v1")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic notificationFailedTopic() {
        return TopicBuilder.name("notification.failed.v1")
                .partitions(3)
                .replicas(1)
                .build();
    }
}
