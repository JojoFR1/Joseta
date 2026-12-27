package dev.jojofr.joseta.annotations.interactions;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a command interaction with its associated module instance, method, name and parameters.
 */
public class Command extends Interaction {
    private final List<Parameter> parameters = new ArrayList<>();

    public Command(Object module, Method method, String name, boolean guildOnly) throws IllegalAccessException {
        super(module, method, name, guildOnly);
        this.handle = this.handle.asSpreader(Object[].class, method.getParameterCount());
    }

    public List<Parameter> getParameters() { return parameters; }

    public void addParameter(Parameter parameter) { parameters.add(parameter); }

    public record Parameter(Class<?> type, String name, boolean required, boolean autoComplete) {}
}
