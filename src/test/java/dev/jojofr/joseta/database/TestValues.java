package dev.jojofr.joseta.database;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.stream.Stream;

public final class TestValues {
    private  TestValues() {}
    
    public static Object of(Type type, IntSupplier numbers) throws ReflectiveOperationException {
        if (type instanceof ParameterizedType list) return List.of(of(list.getActualTypeArguments()[0], numbers));
        if (type instanceof Class<?> record && record.isRecord()) return record(record, numbers);
        
        int number = numbers.getAsInt();
        if (type instanceof Class<?> constants && constants.isEnum()) return constants.getEnumConstants()[number % constants.getEnumConstants().length];
        if (type == long.class || type == Long.class) return (long) number;
        if (type == int.class || type == Integer.class) return number;
        if (type == boolean.class || type == Boolean.class) return number % 2 == 0;
        if (type == String.class) return "t" + number;
        if (type == Instant.class) return Instant.EPOCH.plusSeconds(number);
        if (type == long[].class) return new long[] { number };
        
        throw new IllegalArgumentException("The tests can't build a " + type.getTypeName() + " yet. Add it to TestValues.");
    }
    
    private static Object record(Class<?> type, IntSupplier numbers) throws ReflectiveOperationException {
        RecordComponent[] components = type.getRecordComponents();
        Object[] values = new Object[components.length];
        for (int i = 0; i < values.length; i++) values[i] = of(components[i].getGenericType(), numbers);
        
        Class<?>[] types = Stream.of(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        return type.getDeclaredConstructor(types).newInstance(values);
    }
    
    public static Map<String, Object> fieldsOf(Object record) throws ReflectiveOperationException {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (RecordComponent component : record.getClass().getRecordComponents()) {
            Object value = component.getAccessor().invoke(record);
            
            if (value instanceof Record) fieldsOf(value).forEach((name, field) -> fields.put(component.getName() + "." + name, field));
            else fields.put(component.getName(), value);
        }
        return fields;
    }
}
