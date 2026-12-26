package dev.jojofr.joseta;

import dev.jojofr.joseta.annotations.EventModule;
import dev.jojofr.joseta.annotations.InteractionModule;
import dev.jojofr.joseta.annotations.Modules;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.annotation.Annotation;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ModulesTest {
    @Test
    void everyInteractionModuleIsListed() { assertEquals(annotatedWith(InteractionModule.class), namesOf(Modules.interactions())); }
    @Test
    void everyEventModuleIsListed() { assertEquals(annotatedWith(EventModule.class), namesOf(Modules.events())); }
    
    private static Set<String> namesOf(List<Object> modules) {
        return modules.stream().map(module -> module.getClass().getName()).collect(Collectors.toCollection(TreeSet::new));
    }
    
    private static Set<String> annotatedWith(Class<? extends Annotation> annotation) {
        try {
            Path root = Path.of(Modules.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            try (Stream<Path> files = Files.walk(root)) {
                return files.map(file -> root.relativize(file).toString())
                    .filter(name -> name.endsWith(".class"))
                    .map(name -> name.substring(0, name.length() - ".class".length()).replace('/', '.').replace('\\', '.'))
                    .filter(name -> load(name).isAnnotationPresent(annotation))
                    .collect(Collectors.toCollection(TreeSet::new));
            }
        }
        catch (IOException e) { throw new UncheckedIOException(e); }
        catch (URISyntaxException e) { throw new IllegalStateException(e); }
    }
    
    private static Class<?> load(String name) {
        try { return Class.forName(name, false, ModulesTest.class.getClassLoader()); }
        catch (ClassNotFoundException e) { throw new RuntimeException(e); }
    }
}
