package dev.jojofr.joseta.database.entities;

import java.time.Instant;

public record MessageEntity(
    long id,
    
    long guildId,
    long channelId,
    long authorId,
    String content,
    String markovContent,
    Instant createdAt
) {
    public MessageEntity withMarkovContent(String markovContent) {
        return new MessageEntity(id, guildId, channelId, authorId, content, markovContent, createdAt);
    }
}
