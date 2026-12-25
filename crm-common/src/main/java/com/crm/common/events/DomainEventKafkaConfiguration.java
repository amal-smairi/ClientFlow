package com.crm.common.events;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
@ConditionalOnClass(ConcurrentKafkaListenerContainerFactory.class)
@ConditionalOnProperty(name = "crm.kafka.consumer.enabled", havingValue = "true")
public class DomainEventKafkaConfiguration {
    @Bean
    public ConsumerFactory<String, String> domainEventConsumerFactory(KafkaProperties properties) {
        Map<String, Object> settings = new HashMap<>(properties.buildConsumerProperties());
        settings.put(org.apache.kafka.clients.consumer.ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        settings.put(org.apache.kafka.clients.consumer.ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        settings.put(org.apache.kafka.clients.consumer.ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 10);
        return new DefaultKafkaConsumerFactory<>(settings);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> domainEventKafkaListenerContainerFactory(
            ConsumerFactory<String, String> domainEventConsumerFactory,
            DomainEventDeadLetterPublisher deadLetters) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(domainEventConsumerFactory);
        factory.setConcurrency(1);
        factory.setCommonErrorHandler(new org.springframework.kafka.listener.DefaultErrorHandler(
                (record, failure) -> deadLetters.publish(
                        record.topic(), record.key(), (String) record.value(), failure),
                new org.springframework.util.backoff.FixedBackOff(1000L, 2L)));
        factory.getContainerProperties().setAckMode(
                org.springframework.kafka.listener.ContainerProperties.AckMode.RECORD);
        return factory;
    }
}
