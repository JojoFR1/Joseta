package dev.jojofr.joseta.database.entities;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

public record ReminderEntity(
    long id,
    
    long guildId,
    long channelId,
    long userId,
    
    String text,
    Instant createdAt,
    Instant remindAt,
    long repeatAfter,
    boolean dm,
    boolean repeat
) {
    public static ReminderEntity create(long guildId, long channelId, long userId, String text, Instant remindAt, long repeatAfter, boolean dm) {
        return  new ReminderEntity(0, guildId, channelId, userId, text, Instant.now(), remindAt, repeatAfter, dm, repeatAfter > 0);
    }
    
    public ReminderEntity withEdit(String text, Instant remindAt, long repeatAfter, boolean dm) {
        return new ReminderEntity(id, guildId, channelId, userId, text, createdAt, remindAt, repeatAfter, dm, repeatAfter > 0);
    }
}
