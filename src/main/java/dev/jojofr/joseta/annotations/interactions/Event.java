package dev.jojofr.joseta.annotations.interactions;

import dev.jojofr.joseta.annotations.types.EventPriority;
import dev.jojofr.joseta.utils.Log;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

/**
 * Represents an event with its associated module instance and method.
 */
public class Event {
    private final MethodHandle handle;
    private final EventPriority priority;
    private final boolean guildOnly;
    
    public Event(Object module, Method method, EventPriority priority, boolean guildOnly) throws IllegalAccessException {
        this.priority = priority;
        this.guildOnly = guildOnly;
        this.handle = MethodHandles.lookup().unreflect(method).bindTo(module);
    }
    
    public MethodHandle getHandle() { return handle; }
    public EventPriority getPriority() { return priority; }
    public boolean isGuildOnly() { return guildOnly; }
}
