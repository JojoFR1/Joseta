package dev.jojofr.joseta.database;

import dev.jojofr.joseta.database.daos.BotDao;
import dev.jojofr.joseta.database.entities.ConfigurationEntity;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.core.mapper.reflect.ReflectionMappers;
import org.jdbi.v3.sqlobject.statement.SqlBatch;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class DatabaseTest {
    private static final Pattern INSERT = Pattern.compile("INSERT INTO (\\w+)");
    
    private static EmbeddedPostgres postgres;
    private static Jdbi jdbi;
    
    @BeforeAll
    static void start() throws IOException {
        postgres = EmbeddedPostgres.start();
        jdbi = Database.connect(postgres.getPostgresDatabase());
        
        // A column without a field in its entity is an error
        jdbi.getConfig(ReflectionMappers.class).setStrictMatching(true);
        // No foreign keys: the rows of the tests belong to guilds and users that don't exist
        jdbi.useHandle(handle -> handle.execute("ALTER DATABASE postgres SET session_replication_role = 'replica'"));
    }
    
    @AfterAll
    static void stop() throws IOException { postgres.close(); }
    
    // Fails on an unknown table or column, a wrong parameter name or type, or a result that doesn't fit its record.
    @ParameterizedTest(name = "{0}")
    @MethodSource("daoMethods")
    void everyMethodRuns(Method method) throws Exception {
        // Once, or once per constant if the method takes an enum
        int runs = Stream.of(method.getParameterTypes()).filter(Class::isEnum).mapToInt(type -> type.getEnumConstants().length).max().orElse(1);
        
        for (int run = 1; run <= runs; run++) {
            int number = run;
            jdbi.useTransaction(handle -> {
                // One row per table, because some queries always return one
                for (Named<Method> insert : insertMethods().toList()) call(handle, insert.getPayload(), () -> number);
                
                call(handle, method, () -> number);
                handle.rollback();
            });
        }
    }
    
    // Saves an entity, then changes its fields one by one. Fails on a field that is not saved, or saved in the wrong column.
    @ParameterizedTest(name = "{0}")
    @MethodSource("insertMethods")
    void everyFieldIsSaved(Method insert) throws Exception {
        Class<?> entity = entityOf(insert);
        int fieldCount = TestValues.fieldsOf(TestValues.of(entity, () -> 0)).size();
        
        // Each field is built from its own number. They are far apart, so two fields never have the same value
        int[] numbers = IntStream.range(0, fieldCount).map(i -> i * 100).toArray();
        
        jdbi.useTransaction(handle -> {
            // Ten times each, to also go through every constant of the enums
            for (int change = 0; change < fieldCount * 10; change++) {
                call(handle, insert, IntStream.of(numbers).iterator()::nextInt);
                
                Object expected = TestValues.of(entity, IntStream.of(numbers).iterator()::nextInt);
                assertEquals(Set.of(), unsavedFields(handle, insert, expected), "These fields are not saved correctly");
                
                numbers[change % fieldCount]++;
            }
            
            handle.rollback();
        });
    }
    
    // Compares an entity with the closest row of its table, and returns the names of the fields that differ.
    private static Set<String> unsavedFields(Handle handle, Method insert, Object entity) throws ReflectiveOperationException {
        String table = tableOf(insert);
        Map<String, Object> expected = TestValues.fieldsOf(entity);
        
        // PostgreSQL chooses the value of these columns
        expected.keySet().removeAll(handle.createQuery("SELECT column_name FROM information_schema.columns WHERE table_name = :table AND is_identity = 'YES'")
            .bind("table", table).mapTo(String.class).list());
        
        Set<String> closest = expected.keySet();
        for (Object row : handle.createQuery("SELECT * FROM " + table).mapTo(entity.getClass()).list()) {
            Map<String, Object> saved = TestValues.fieldsOf(row);
            
            Set<String> different = new LinkedHashSet<>(expected.keySet());
            different.removeIf(name -> Objects.equals(expected.get(name), saved.get(name)));
            if (different.size() < closest.size()) closest = different;
        }
        
        return closest;
    }
    
    private static void call(Handle handle, Method method, IntSupplier numbers) throws Exception {
        Object[] arguments = new Object[method.getParameterCount()];
        for (int i = 0; i < arguments.length; i++) arguments[i] = TestValues.of(method.getGenericParameterTypes()[i], numbers);
        
        try { method.invoke(handle.attach(method.getDeclaringClass()), arguments); }
        catch (InvocationTargetException e) { throw e.getCause() instanceof Exception cause ? cause : e; } // The error from JDBI, which shows the query
    }
    
    // Every method of every DAO that {@link Database} gives access to.
    private static Stream<Named<Method>> daoMethods() {
        return Stream.of(Database.class.getMethods())
            .map(Method::getReturnType)
            .filter(type -> type.getPackage() == BotDao.class.getPackage())
            .flatMap(dao -> Stream.of(dao.getDeclaredMethods()))
            .filter(method -> !method.isSynthetic())
            .filter(method -> !List.of(method.getParameterTypes()).contains(ConfigurationEntity.class)) // Until it becomes a record
            .map(method -> Named.of(method.getDeclaringClass().getSimpleName() + "." + method.getName(), method));
    }
    
    // The ones that save a whole entity: an INSERT with a record, or a list of them, as only parameter.
    private static Stream<Named<Method>> insertMethods() {
        return daoMethods().filter(method -> tableOf(method.getPayload()) != null
            && method.getPayload().getParameterCount() == 1
            && entityOf(method.getPayload()).isRecord());
    }
    
    private static Class<?> entityOf(Method insert) {
        Type type = insert.getGenericParameterTypes()[0];
        return (Class<?>) (type instanceof ParameterizedType list ? list.getActualTypeArguments()[0] : type);
    }
    
    // Returns the table of an INSERT, or null for another query.
    private static String tableOf(Method method) {
        SqlUpdate update = method.getAnnotation(SqlUpdate.class);
        SqlBatch batch = method.getAnnotation(SqlBatch.class);
        
        Matcher insert = INSERT.matcher(update != null ? update.value() : batch != null ? batch.value() : "");
        return insert.find() ? insert.group(1) : null;
    }
}
