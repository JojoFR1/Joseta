package dev.jojofr.joseta.entities;

import dev.jojofr.joseta.database.Database;

import java.time.Instant;

public record GuildStatsCache(
    int totalMessages,
    long totalVoiceTime,
    Leaderboard messages,
    Leaderboard voice,
    Leaderboard counting,
    Leaderboard countingSpecial,
    Instant timestamp
) {
    public static GuildStatsCache create(long guildId, long[] excludedChannelIds) {
        return new GuildStatsCache(
            Database.messages().getGuildMessageCountExcludingChannels(guildId, excludedChannelIds),
            Database.users().getTotalTimeVoice(guildId),
            new Leaderboard((limit, offset) -> Database.messages().getMessageLeaderboard(guildId, limit, offset, excludedChannelIds)),
            new Leaderboard((limit, offset) -> Database.users().getVoiceLeaderboard(guildId, limit, offset)),
            new Leaderboard((limit, offset) -> Database.users().getCountingLeaderboard(guildId, limit, offset)),
            new Leaderboard((limit, offset) -> Database.users().getCountingSpecialLeaderboard(guildId, limit, offset)),
            Instant.now()
        );
    }
}
