package dev.jojofr.joseta.events;

import dev.jojofr.joseta.JosetaBot;
import dev.jojofr.joseta.commands.ConfigurationCommand;
import dev.jojofr.joseta.commands.ModerationCommands;
import dev.jojofr.joseta.commands.ReminderCommand;
import dev.jojofr.joseta.commands.StatsCommand;
import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.ReminderDao;
import dev.jojofr.joseta.database.daos.SanctionDao;
import dev.jojofr.joseta.database.entities.ReminderEntity;
import dev.jojofr.joseta.database.entities.SanctionEntity;
import dev.jojofr.joseta.utils.BotCache;
import dev.jojofr.joseta.utils.DiscordTimestamp;
import dev.jojofr.joseta.utils.Log;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public class ScheduledEvents {
    private static final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    
    public static void schedule() {
        // Check reminders every minute
        scheduleSafely(ScheduledEvents::checkReminders, 0, 1);
        // Check expired sanctions every 15 minutes
        scheduleSafely(ScheduledEvents::checkExpiredSanctions, 0, 15);
        // Check expired entities every 30 minutes
        scheduleSafely(ScheduledEvents::checkExpiredEntities, 30, 30);
    }
    
    private static void scheduleSafely(Runnable task, long delayMinutes, long periodMinutes) {
        scheduler.scheduleAtFixedRate(() -> {
            try { task.run(); }
            catch (RuntimeException e) { Log.err("A scheduled task failed. It will run again at its next period.", e); }
        }, delayMinutes, periodMinutes, TimeUnit.MINUTES);
    }
    
    public static void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                Log.warn("The scheduled event thread shutdown 10 second limit was exceeded. Force shutting down...");
                scheduler.shutdownNow();
            }
        } catch (InterruptedException ie) {
            scheduler.shutdownNow();
        }
    }
    
    
    public static final String REMINDER_PREMESSAGE = "⏰ Rappel pour <@%userid%>:\n ```%message%```";
    public static final int REMINDER_MAX_MESSAGE_LENGTH = Message.MAX_CONTENT_LENGTH - REMINDER_PREMESSAGE.replace("%message%", "").replace("%userid%", "").length();
    
    private static void checkReminders() {
        List<ReminderEntity> reminders = Database.withExtension(ReminderDao.class, dao -> dao.getExpiredReminders());
        if (reminders.isEmpty()) return;
        
        for (ReminderEntity reminder : reminders) {
            try { sendReminder(reminder); }
            catch (RuntimeException e) { Log.err("Failed to send reminder ID {}, in channel ID {}.", e, reminder.id, reminder.channelId); }
        }
    }
    
    private static void sendReminder(ReminderEntity reminder) {
        MessageChannel channel = JosetaBot.get().getChannelById(MessageChannel.class, reminder.channelId);
        boolean shouldDm = reminder.dm || channel == null;
        
        String message = REMINDER_PREMESSAGE.replace("%userid%", String.valueOf(reminder.userId))
            .replace("%message%", reminder.text);
        if (!shouldDm) {
            channel.sendMessage(message).setAllowedMentions(Collections.singleton(Message.MentionType.USER)).queue(
                success -> {
                    if (!reminder.repeat) {
                        Database.useExtension(ReminderDao.class, dao -> dao.delete(reminder.id));
                        return;
                    }
                    
                    reminder.remindAt = Instant.now().plusSeconds(reminder.repeatAfter);
                    Database.useExtension(ReminderDao.class, dao -> dao.update(reminder));
                },
                failure -> Log.err("Failed to send reminder message for reminder ID {}, in channel ID {}", failure, reminder.id, reminder.channelId)
            );
            return;
        }
        
        JosetaBot.get().retrieveUserById(reminder.userId).queue(
            user -> user.openPrivateChannel().queue(
                privateChannel -> privateChannel.sendMessage(message).queue(
                    success -> {
                        if (!reminder.repeat) {
                            Database.useExtension(ReminderDao.class, dao -> dao.delete(reminder.id));
                            return;
                        }
                        
                        reminder.remindAt = Instant.now().plusSeconds(reminder.repeatAfter);
                        Database.useExtension(ReminderDao.class, dao -> dao.update(reminder));
                    },
                    failure -> {
                        Log.warn("Cannot send reminder DM to user {} (ID: {}) for reminder ID {}", failure, user.getName(), user.getIdLong(), reminder.id);
                        reminder.remindAt = Instant.now().plus(6, ChronoUnit.HOURS);
                        Database.useExtension(ReminderDao.class, dao -> dao.update(reminder));
                        
                        if (channel == null) return;
                        channel.sendMessage("⚠️ "+ user.getAsMention() +", je n'ai pas pu t'envoyer un message privé pour ton rappel. Je réessayerai plus tard, vérifie que je peux t'envoyer des messages privés.").queue();
                    }
                )),
            failure -> {
                Log.warn("Failed to retrieve user {} (ID: {}) for reminder ID {}. The reminder will be deleted.", failure, reminder.userId, reminder.id);
                Database.useExtension(ReminderDao.class, dao -> dao.delete(reminder.id));
            });
    }
    
    private static void checkExpiredSanctions() {
        List<SanctionEntity> sanctions = Database.withExtension(SanctionDao.class, dao -> dao.getExpiredSanctions());
        if (sanctions.isEmpty()) return;
        
        for (SanctionEntity sanction : sanctions) {
            Guild guild = JosetaBot.get().getGuildById(sanction.guildId);
            Database.useExtension(SanctionDao.class, dao -> dao.upsert(sanction.setExpired(true)));
            
            if (guild == null) continue;
            
            // Only ban need action on expiry, others are automatic
            JosetaBot.get().retrieveUserById(sanction.userId).queue(
                user -> {
                    if (sanction.type == SanctionEntity.SanctionType.BAN)
                        guild.unban(user).queue(
                            null,
                            failure -> Log.warn("Failed to unban user {} (ID: {}) on sanction expiry ID {}", failure, user.getAsTag(), user.getIdLong(), sanction.getSanctionId())
                        );
                    
                    user.openPrivateChannel().queue(
                        channel ->
                            channel.sendMessage("Votre sanction sur le serveur **`"+ guild.getName() +"`** d'identifiant **`"+ sanction.getSanctionId() +"`** du "+ DiscordTimestamp.from(sanction.createdAt).longFull() +" a expiré.\n\n-# ***Ceci est un message automatique. Toutes contestations doivent se faire avec le modérateur responsable***").queue(
                                null,
                                failure -> Log.err("Failed to send private message to user {} (ID: {}) for expired sanction ID {}", failure, user.getAsTag(), user.getIdLong(), sanction.getSanctionId())
                            ),
                        failure -> Log.err("Failed to open private channel for user {} (ID: {}) for expired sanction ID {}", failure, user.getAsTag(), user.getIdLong(), sanction.getSanctionId())
                    );
                },
                failure -> Log.err("Failed to retrieve user {} (ID: {}) for expired sanction ID {}", failure, sanction.userId, sanction.getSanctionId())
            );
        }
    }
    
    private static void checkExpiredEntities() {
        removeExpiredEntities(ConfigurationCommand.configurationMessages, message -> message.timestamp, 15 * 60);
        removeExpiredEntities(ModerationCommands.modlogMessages, message -> message.timestamp, 15 * 60);
        removeExpiredEntities(ReminderCommand.reminderListMessages, message -> message.timestamp, 15 * 60);
        removeExpiredEntities(StatsCommand.statsMessages, message -> message.timestamp, 30 * 60);
        BotCache.checkExpiredStatsCache(12 * 60 * 60);
    }
    
    private static <T> void removeExpiredEntities(Map<?, T> messages, Function<T, Instant> instantGetter, int expirationSeconds) {
        Instant expiration = Instant.now().minusSeconds(expirationSeconds);
        
        messages.entrySet().removeIf(entry ->
            entry.getValue() == null || instantGetter.apply(entry.getValue()).isBefore(expiration)
        );
    }
}
