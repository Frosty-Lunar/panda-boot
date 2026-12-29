package com.panda.system.interfaces.websocket.push;

import com.panda.system.domain.vo.monitor.cache.CacheMonitorSnapshot;
import com.panda.system.domain.vo.monitor.SystemProcessVO;
import com.panda.system.application.service.monitor.CacheMonitorService;
import com.panda.system.application.service.monitor.SystemMonitorService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

@Component
public class MonitorTopicPublisher {
    private static final Logger log = LoggerFactory.getLogger(MonitorTopicPublisher.class);
    private static final int SYSTEM_PROCESS_LIMIT = 20;

    private final SystemMonitorService systemMonitorService;
    private final CacheMonitorService cacheMonitorService;
    private final ScheduledExecutorService scheduler;
    private final Map<MonitorTopic, TopicState> topics = new EnumMap<>(MonitorTopic.class);

    public MonitorTopicPublisher(SystemMonitorService systemMonitorService, CacheMonitorService cacheMonitorService) {
        this.systemMonitorService = systemMonitorService;
        this.cacheMonitorService = cacheMonitorService;
        this.scheduler = Executors.newScheduledThreadPool(2,
                Thread.ofVirtual().name("ws-monitor-topic-", 0L).factory());
        for (MonitorTopic topic : MonitorTopic.values()) {
            this.topics.put(topic, new TopicState());
        }
    }

    public void subscribe(String sessionId, MonitorTopic topic, long intervalMs, Consumer<MonitorTopicSnapshot> delivery) {
        TopicState state = this.topics.get(topic);
        if (state == null) {
            return;
        }
        synchronized (state) {
            state.subscriptions.put(sessionId,
                    new Subscription(intervalMs, System.currentTimeMillis(), delivery, ++state.subscriptionSequence));
            this.reschedule(topic, state);
        }
    }

    public void unsubscribe(String sessionId, MonitorTopic topic) {
        TopicState state = this.topics.get(topic);
        if (state == null) {
            return;
        }
        synchronized (state) {
            state.subscriptions.remove(sessionId);
            this.reschedule(topic, state);
        }
    }

    public boolean setInterval(String sessionId, MonitorTopic topic, long intervalMs) {
        TopicState state = this.topics.get(topic);
        if (state == null) {
            return false;
        }
        synchronized (state) {
            Subscription existing = state.subscriptions.get(sessionId);
            if (existing == null) {
                return false;
            }
            state.subscriptions.put(sessionId,
                    new Subscription(intervalMs, System.currentTimeMillis(), existing.delivery(), ++state.subscriptionSequence));
            this.reschedule(topic, state);
            return true;
        }
    }

    public void unsubscribeAll(String sessionId) {
        for (MonitorTopic topic : MonitorTopic.values()) {
            this.unsubscribe(sessionId, topic);
        }
    }

    int subscriberCount(MonitorTopic topic) {
        TopicState state = this.topics.get(topic);
        if (state == null) {
            return 0;
        }
        synchronized (state) {
            return state.subscriptions.size();
        }
    }

    void publishNow(MonitorTopic topic) {
        TopicState state = this.topics.get(topic);
        if (state == null) {
            return;
        }
        long scheduleGeneration;
        synchronized (state) {
            scheduleGeneration = state.scheduleGeneration;
        }
        this.publishDue(topic, state, scheduleGeneration);
    }

    private void reschedule(MonitorTopic topic, TopicState state) {
        if (state.subscriptions.isEmpty()) {
            this.cancel(state);
            return;
        }
        long intervalMs = state.subscriptions.values().stream()
                .mapToLong(Subscription::intervalMs).min().orElse(1000L);
        if (state.future == null || state.future.isCancelled() || state.future.isDone()
                || state.scheduleIntervalMs != intervalMs) {
            this.cancel(state);
            state.scheduleIntervalMs = intervalMs;
            long scheduleGeneration = ++state.scheduleGeneration;
            state.future = this.scheduler.scheduleWithFixedDelay(
                    () -> this.publishDue(topic, state, scheduleGeneration), 0L, intervalMs, TimeUnit.MILLISECONDS);
        }
    }

    private void publishDue(MonitorTopic topic, TopicState state, long scheduleGeneration) {
        long now = System.currentTimeMillis();
        List<DueSubscription> due;
        synchronized (state) {
            if (state.scheduleGeneration != scheduleGeneration || state.subscriptions.isEmpty()) {
                return;
            }
            due = state.subscriptions.entrySet().stream()
                    .filter((entry) -> now >= entry.getValue().nextDueAt())
                    .map((entry) -> new DueSubscription(entry.getKey(), entry.getValue().generation()))
                    .toList();
            if (due.isEmpty()) {
                return;
            }
            due.forEach((subscription) -> state.subscriptions.computeIfPresent(subscription.sessionId(),
                    (key, current) -> current.generation() != subscription.generation()
                            ? current
                            : new Subscription(current.intervalMs(), now + current.intervalMs(),
                                    current.delivery(), current.generation())));
        }
        if (due.stream().noneMatch((subscription) -> this.isCurrentSubscription(state, scheduleGeneration, subscription))) {
            return;
        }
        MonitorTopicSnapshot snapshot = this.sample(topic, state.sequence.incrementAndGet(), now);
        if (snapshot == null) {
            return;
        }
        due.forEach((subscription) -> {
            Consumer<MonitorTopicSnapshot> delivery = this.currentDelivery(state, scheduleGeneration, subscription);
            if (delivery != null) {
                try {
                    delivery.accept(snapshot);
                } catch (Exception e) {
                    log.debug("监控主题推送失败，等待连接清理 topic={}, sessionId={}",
                            topic.wireName(), subscription.sessionId());
                }
            }
        });
    }

    private boolean isCurrentSubscription(TopicState state, long scheduleGeneration, DueSubscription subscription) {
        return this.currentDelivery(state, scheduleGeneration, subscription) != null;
    }

    private Consumer<MonitorTopicSnapshot> currentDelivery(TopicState state, long scheduleGeneration,
                                                           DueSubscription subscription) {
        synchronized (state) {
            if (state.scheduleGeneration != scheduleGeneration) {
                return null;
            }
            Subscription current = state.subscriptions.get(subscription.sessionId());
            return current != null && current.generation() == subscription.generation() ? current.delivery() : null;
        }
    }

    private MonitorTopicSnapshot sample(MonitorTopic topic, long sequence, long sampledAt) {
        try {
            if (topic == MonitorTopic.CACHE) {
                CacheMonitorSnapshot snapshot = this.cacheMonitorService.getSnapshot();
                return new MonitorTopicSnapshot(topic, sequence, snapshot.sampledAt(), snapshot);
            }
            List<SystemProcessVO> processes = this.systemMonitorService.getTopProcesses(SYSTEM_PROCESS_LIMIT);
            return new MonitorTopicSnapshot(topic, sequence, sampledAt,
                    new SystemMonitorPayload(processes == null ? List.of() : processes));
        } catch (Exception e) {
            log.warn("采样监控主题失败 topic={}", topic.wireName(), e);
            return null;
        }
    }

    private void cancel(TopicState state) {
        if (state.future != null) {
            state.future.cancel(false);
            state.future = null;
        }
        ++state.scheduleGeneration;
        state.scheduleIntervalMs = 0L;
    }

    @PreDestroy
    public void destroy() {
        this.topics.values().forEach((state) -> {
            synchronized (state) {
                this.cancel(state);
                state.subscriptions.clear();
            }
        });
        this.topics.clear();
        this.scheduler.shutdownNow();
    }

    public record MonitorTopicSnapshot(MonitorTopic topic, long sequence, long sampledAt, Object data) {
    }

    public record SystemMonitorPayload(List<SystemProcessVO> processes) {
    }

    private record DueSubscription(String sessionId, long generation) {
    }

    private record Subscription(long intervalMs, long nextDueAt, Consumer<MonitorTopicSnapshot> delivery,
                                long generation) {
    }

    private static final class TopicState {
        private final Map<String, Subscription> subscriptions = new HashMap<>();
        private final AtomicLong sequence = new AtomicLong();
        private long subscriptionSequence;
        private long scheduleGeneration;
        private ScheduledFuture<?> future;
        private long scheduleIntervalMs;
    }
}
