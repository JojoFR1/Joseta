package dev.jojofr.joseta.database.entities;

import dev.jojofr.joseta.database.TestValues;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Random;
import java.util.function.IntSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ConfigurationEntityTest {
    @Test
    void everyWithMethodChangesOnlyItsField() throws ReflectiveOperationException {
        checkWithMethods(ConfigurationEntity.class);
    }
    
    private static void checkWithMethods(Class<?> record) throws ReflectiveOperationException {
        Random random = new Random(42); // Always the same values, so a failure can be reproduced
        IntSupplier numbers = () -> random.nextInt(1000);
        
        for (Method with : record.getDeclaredMethods()) {
            if (!with.getName().startsWith("with")) continue;
            
            // Several times: two swapped booleans are only visible when they are different
            for (int i = 0; i < 20; i++) {
                Object before = TestValues.of(record, numbers);
                Object value = TestValues.of(with.getParameterTypes()[0], numbers);
                Object after = with.invoke(before, value);
                
                for (RecordComponent field : record.getRecordComponents()) {
                    boolean changed = with.getName().equalsIgnoreCase("with" + field.getName());
                    assertEquals(changed ? value : field.getAccessor().invoke(before), field.getAccessor().invoke(after), with.getName() + "() gives a wrong " + field.getName());
                }
            }
        }
        
        for (RecordComponent field : record.getRecordComponents())
            if (field.getType().isRecord()) checkWithMethods(field.getType());
    }
}
