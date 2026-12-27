package com.ecom.ProductService.Kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    // topic this service produces to; created on startup if it does not exist
    @Bean
    public NewTopic inventoryResultTopic() {
        return TopicBuilder.name(Topics.INVENTORY_RESULT).partitions(3).replicas(1).build();
    }

    // partition -1 = let Kafka choose, so the .DLT topic may have fewer partitions than the source topic
    // retry a failing message 3 times (1s apart), then park it in "<topic>.DLT" instead of blocking the partition
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> template) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template, (record, ex) -> new TopicPartition(record.topic() + ".DLT", -1)), new FixedBackOff(1000L, 3L));
    }
}
