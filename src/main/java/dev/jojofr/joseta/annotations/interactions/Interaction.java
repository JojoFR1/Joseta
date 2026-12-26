package dev.jojofr.joseta.annotations.interactions;

import dev.jojofr.joseta.utils.Log;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

/**
 * Represents an interaction (commands, button, ...) with its associated module instance, method, and name.
 */
public class Interaction {
    protected MethodHandle handle;
    private final String name;
    private final boolean guildOnly;
    
    public Interaction(Object module, Method method, String name, boolean guildOnly) throws IllegalAccessException {
        this.guildOnly = guildOnly;
        this.name = name;
        this.handle = MethodHandles.lookup().unreflect(method).bindTo(module);
    }
    
    public MethodHandle getHandle() { return handle; }
    public String getName() { return name; }
    public boolean isGuildOnly() { return guildOnly; }
    
    public static class Wildcard {
        public final Interaction interaction;
        public final String prefix;
        public final String suffix;
        
        public Wildcard(Interaction interaction, String prefix, String suffix) {
            this.interaction = interaction;
            this.prefix = prefix;
            this.suffix = suffix;
        }
        
        public boolean matches(String id) {
            return id.startsWith(prefix) && id.endsWith(suffix);
        }
    }
}
