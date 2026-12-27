package dev.jojofr.joseta.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.jojofr.joseta.database.daos.*;
import dev.jojofr.joseta.database.entities.*;
import dev.jojofr.joseta.utils.Log;
import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.HandleCallback;
import org.jdbi.v3.core.HandleConsumer;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.core.argument.AbstractArgumentFactory;
import org.jdbi.v3.core.argument.Argument;
import org.jdbi.v3.core.async.JdbiExecutor;
import org.jdbi.v3.core.config.ConfigRegistry;
import org.jdbi.v3.core.extension.ExtensionCallback;
import org.jdbi.v3.core.extension.ExtensionConsumer;
import org.jdbi.v3.core.mapper.reflect.ConstructorMapper;
import org.jdbi.v3.postgres.PostgresPlugin;
import org.jdbi.v3.sqlobject.SqlObjectPlugin;

import javax.sql.DataSource;
import java.sql.Types;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public class Database {
    private static HikariDataSource dataSource;
    private static Jdbi jdbi;
    
    private static ExecutorService executor;
    private static ExecutorService messageWriter;
    
    private static BotDao bot;
    private static GuildDao guilds;
    private static ConfigurationDao configurations;
    private static MarkovBlacklistDao markovBlacklist;
    private static UserDao users;
    private static SanctionDao sanctions;
    private static ReminderDao reminders;
    private static MessageDao messages;
    private static MessageAttachmentDao messageAttachments;
    
    public static boolean initialize(String user, String password, String host, String port, String database) {
        if (user == null || user.isBlank()) {
            Log.err("Database user is not provided.");
            return false;
        }
        if (password == null || password.isBlank()) Log.warn("Database password is not provided.");
        
        if (host == null || host.isBlank()) Log.warn("Database host is not provided. Using default host 'localhost'.");
        if (port == null || port.isBlank()) Log.warn("Database port is not provided. Using default port 5432.");
        if (database == null || database.isBlank()) {
            Log.err("Database name is not provided.");
            return false;
        }
        
        String url = "jdbc:postgresql://"
                    + (host != null && !host.isBlank() ? host : "localhost") + ":"
                    + (port != null && !port.isBlank() ? port : "5432") + "/"
                    + database;
        
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(user);
        config.setPassword(password);
        config.setMaximumPoolSize(6);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10_000);
        config.setIdleTimeout(600_000);
        config.setMaxLifetime(1_800_000);
        config.setPoolName("JosetaHikariPool");
        
        try {
            dataSource = new HikariDataSource(config);
            
            jdbi = connect(dataSource);
            
            bot = jdbi.onDemand(BotDao.class);
            guilds = jdbi.onDemand(GuildDao.class);
            configurations = jdbi.onDemand(ConfigurationDao.class);
            markovBlacklist = jdbi.onDemand(MarkovBlacklistDao.class);
            users = jdbi.onDemand(UserDao.class);
            sanctions = jdbi.onDemand(SanctionDao.class);
            reminders = jdbi.onDemand(ReminderDao.class);
            messages = jdbi.onDemand(MessageDao.class);
            messageAttachments = jdbi.onDemand(MessageAttachmentDao.class);
            
            executor = Executors.newFixedThreadPool(4);
            messageWriter = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("MessageWriter").factory());
            
            return true;
        } catch (Exception e) {
            Log.err("Database initialization failed.", e);
            return false;
        }
    }
    
    static Jdbi connect(DataSource dataSource) {
        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:database")
            .validateMigrationNaming(true)
            .loggers("slf4j")
            .load()
            .migrate();
        
        Jdbi jdbi = Jdbi.create(dataSource);
        jdbi.installPlugin(new SqlObjectPlugin()).installPlugin(new PostgresPlugin());
        
        jdbi.registerRowMapper(ConstructorMapper.factory(GuildEntity.class));
        jdbi.registerRowMapper(ConstructorMapper.factory(MessageEntity.class));
        jdbi.registerRowMapper(ConstructorMapper.factory(MessageAttachmentEntity.class));
        jdbi.registerRowMapper(ConstructorMapper.factory(SanctionEntity.class));
        jdbi.registerRowMapper(ConstructorMapper.factory(ReminderEntity.class));
        jdbi.registerRowMapper(ConstructorMapper.factory(UserEntity.class));
        jdbi.registerRowMapper(ConstructorMapper.factory(ConfigurationEntity.class));
        jdbi.registerRowMapper(ConstructorMapper.factory(LeaderboardEntry.class));
        
        jdbi.registerArgument(new AbstractArgumentFactory<SanctionEntity.SanctionType>(Types.CHAR) {
            @Override
            protected Argument build(SanctionEntity.SanctionType value, ConfigRegistry config) {
                return (position, statement, ctx) -> statement.setString(position, String.valueOf(value.code));
            }
        });
        jdbi.registerColumnMapper(SanctionEntity.SanctionType.class, (rs, column, ctx) -> SanctionEntity.SanctionType.fromCode(rs.getString(column)));
        
        return jdbi;
    }
    
    public static void close() {
        if (messageWriter != null) messageWriter.close();
        if (executor != null) executor.close();
        if (dataSource != null) dataSource.close();
    }
    
    public static BotDao bot() { return bot; }
    public static GuildDao guilds() { return guilds; }
    public static ConfigurationDao configurations() { return configurations; }
    public static MarkovBlacklistDao markovBlacklist() { return markovBlacklist; }
    public static UserDao users() { return users; }
    public static SanctionDao sanctions() { return sanctions; }
    public static ReminderDao reminders() { return reminders; }
    public static MessageDao messages() { return messages; }
    public static MessageAttachmentDao messageAttachments() { return messageAttachments; }
    
    /**
     * Runs several DAO calls in one transaction, either all of them are saved, or none.
     * <p>
     * JDBI ties the transaction to the current thread, so every DAO called in the task joins it. A call made from
     * another thread ({@link #runAsync}, or a JDA {@code queue()} callback) does not.
     */
    public static void useTransaction(Runnable task) { jdbi.useTransaction(handle -> task.run()); }
    
    /** Same as {@link #useTransaction(Runnable)}, but returns a value. */
    public static <R> R inTransaction(Supplier<R> task) { return jdbi.inTransaction(handle -> task.get()); }
    
    /** The threads for the database work that must not block the caller. For a task without a result, prefer {@link #runAsync}. */
    public static ExecutorService getExecutor() { return executor; }
    
    /**
     * Runs a task in the background, and logs its failure.
     *
     * @param action What the task does, for the log if it fails (e.g. "add voice time")
     */
    public static void runAsync(String action, Runnable task) { execute(executor, action, task); }
    
    /** Same as {@link #runAsync}, but the task run one by one, in the order they were queued. */
    public static void queueMessageWrite(String action, Runnable task) { execute(messageWriter, action, task); }
    
    public static void execute(ExecutorService executor, String action, Runnable task) {
        executor.execute(() -> {
            try { task.run(); }
            catch (RuntimeException e) { Log.err("Failed to {} in the database.", e, action); }
        });
    }
}
