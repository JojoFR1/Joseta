package dev.jojofr.joseta.database.entities;

import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;

import java.time.Instant;

public record UserEntity(
    long id,
    long guildId,
    
    String name,
    String avatarUrl,
    Instant creationDate,
    
    int sanctionCount,
    long timeVoice,
    int countingSuccess,
    int countingFail,
    int countingSpecialSuccess,
    int countingSpecialFail
) {
    public static UserEntity create(Member member) { return create(member.getUser(), member.getGuild().getIdLong()); }
    public static UserEntity create(User user, long guildId) {
        return  new UserEntity(user.getIdLong(), guildId, user.getName(), user.getAvatarUrl(), Instant.ofEpochMilli(user.getTimeCreated().toInstant().toEpochMilli()), 0, 0, 0, 0, 0, 0);
    }
}
