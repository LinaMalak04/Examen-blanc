package ma.enset.exam.analyticsservice.streams;

import ma.enset.exam.analyticsservice.model.OrderMessage;
import ma.enset.exam.analyticsservice.model.OrderStats;
import ma.enset.exam.analyticsservice.model.WindowStats;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.WindowStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.support.serializer.JsonSerde;

import java.time.Duration;

/**
 * Real time Data Analytics : nombre et total des commandes sur des fenetres de 5 secondes.
 * orders --(groupBy)--> fenetres 5 s --(aggregate)--> store "orders-stats" + topic "orders-analytics"
 */
@Configuration
@EnableKafkaStreams
public class OrdersStreamConfig {
    public static final String STORE = "orders-stats";
    public static final String OUTPUT_TOPIC = "orders-analytics";
    public static final Duration WINDOW = Duration.ofSeconds(5);

    @Value("${kafka.orders.topic:orders}")
    private String ordersTopic;

    /** Les topics sont crees au demarrage s'ils n'existent pas (Kafka Streams exige le topic source). */
    @Bean
    public NewTopic ordersTopic() {
        return TopicBuilder.name(ordersTopic).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic analyticsTopic() {
        return TopicBuilder.name(OUTPUT_TOPIC).partitions(1).replicas(1).build();
    }

    @Bean
    public KStream<String, OrderMessage> ordersStream(StreamsBuilder builder) {
        JsonSerde<OrderMessage> orderSerde = new JsonSerde<>(OrderMessage.class).ignoreTypeHeaders().noTypeInfo();
        JsonSerde<OrderStats> statsSerde = new JsonSerde<>(OrderStats.class).ignoreTypeHeaders().noTypeInfo();
        JsonSerde<WindowStats> windowSerde = new JsonSerde<>(WindowStats.class).noTypeInfo();

        KStream<String, OrderMessage> orders = builder.stream(ordersTopic, Consumed.with(Serdes.String(), orderSerde));
        orders
                .groupBy((orderId, order) -> "ALL", Grouped.with(Serdes.String(), orderSerde))
                .windowedBy(TimeWindows.ofSizeWithNoGrace(WINDOW))
                .aggregate(OrderStats::new, (key, order, stats) -> stats.add(order),
                        Materialized.<String, OrderStats, WindowStore<Bytes, byte[]>>as(STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(statsSerde))
                .toStream()
                .map((windowedKey, stats) -> KeyValue.pair(windowedKey.window().startTime().toString(),
                        new WindowStats(windowedKey.window().start(), windowedKey.window().end(), stats.getCount(), stats.getTotal())))
                .to(OUTPUT_TOPIC, Produced.with(Serdes.String(), windowSerde));
        return orders;
    }
}
