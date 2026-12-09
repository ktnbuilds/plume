package com.librasmart.plume.trip.config;

import com.librasmart.plume.trip.event.TripEventProducer;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic tripEventsTopic() {
        return TopicBuilder.name(TripEventProducer.TOPIC)
                .partitions(1)
                .replicas(1)
                .build();
    }
}