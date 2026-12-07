package ma.enset.exam.analyticsservice.web;

import ma.enset.exam.analyticsservice.model.OrderStats;
import ma.enset.exam.analyticsservice.model.WindowStats;
import ma.enset.exam.analyticsservice.streams.OrdersStreamConfig;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyWindowStore;
import org.apache.kafka.streams.state.WindowStoreIterator;
import org.springframework.http.MediaType;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private static final long WINDOW_MS = OrdersStreamConfig.WINDOW.toMillis();
    private final StreamsBuilderFactoryBean streamsFactory;

    public AnalyticsController(StreamsBuilderFactoryBean streamsFactory) {
        this.streamsFactory = streamsFactory;
    }

    public record Snapshot(String status, WindowStats lastWindow, List<WindowStats> windows) {}

    /** Les fenetres des N dernieres secondes (fenetres vides comprises, a 0) lues dans le state store. */
    @GetMapping("/windows")
    public Snapshot windows(@RequestParam(defaultValue = "60") int seconds) {
        KafkaStreams streams = streamsFactory.getKafkaStreams();
        if (streams == null || streams.state() != KafkaStreams.State.RUNNING) {
            return new Snapshot(streams == null ? "NOT_STARTED" : streams.state().name(), null, List.of());
        }
        ReadOnlyWindowStore<String, OrderStats> store = streams.store(
                StoreQueryParameters.fromNameAndType(OrdersStreamConfig.STORE, QueryableStoreTypes.windowStore()));
        long now = Instant.now().toEpochMilli();
        long lastStart = now - (now % WINDOW_MS);              // debut de la fenetre en cours
        long firstStart = lastStart - (long) seconds * 1000;
        Map<Long, OrderStats> found = new HashMap<>();
        try (WindowStoreIterator<OrderStats> it = store.fetch("ALL", Instant.ofEpochMilli(firstStart), Instant.ofEpochMilli(lastStart))) {
            while (it.hasNext()) {
                KeyValue<Long, OrderStats> kv = it.next();
                found.put(kv.key, kv.value);
            }
        }
        List<WindowStats> windows = new ArrayList<>();
        for (long start = firstStart; start < lastStart; start += WINDOW_MS) {   // fenetres terminees uniquement
            OrderStats s = found.getOrDefault(start, new OrderStats());
            windows.add(new WindowStats(start, start + WINDOW_MS, s.getCount(), s.getTotal()));
        }
        return new Snapshot("RUNNING", windows.isEmpty() ? null : windows.get(windows.size() - 1), windows);
    }

    /** Flux temps reel (Server-Sent Events) : un instantane par seconde. */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<Snapshot> stream(@RequestParam(defaultValue = "60") int seconds) {
        return Flux.interval(Duration.ZERO, Duration.ofSeconds(1)).map(i -> {
            try {
                return windows(seconds);
            } catch (Exception e) {
                return new Snapshot("REBALANCING", null, List.of());
            }
        });
    }
}
