package com.stackrivet.task.scheduler;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-process registry used by scheduler adapters.
 */
public final class DefaultScheduledJobRegistry implements ScheduledJobRegistry {

    private final Map<String, ScheduledJobHandler> handlers = new ConcurrentHashMap<>();

    public DefaultScheduledJobRegistry() {
    }

    public DefaultScheduledJobRegistry(Collection<? extends ScheduledJobHandler> initialHandlers) {
        if (initialHandlers != null) {
            initialHandlers.forEach(this::register);
        }
    }

    @Override
    public void register(ScheduledJobHandler handler) {
        if (handler == null) {
            throw new IllegalArgumentException("handler must not be null");
        }
        String name = handler.handlerName();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("handlerName must not be blank");
        }
        ScheduledJobHandler previous = handlers.putIfAbsent(name, handler);
        if (previous != null) {
            throw new IllegalStateException("duplicate scheduled job handler: " + name);
        }
    }

    @Override
    public Optional<ScheduledJobHandler> find(String handlerName) {
        if (handlerName == null || handlerName.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlers.get(handlerName));
    }

    @Override
    public Set<String> handlerNames() {
        return Set.copyOf(handlers.keySet());
    }
}
