package dev.jojofr.joseta.utils;

import dev.jojofr.joseta.JosetaBot;
import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.ConfigurationDao;
import dev.jojofr.joseta.database.daos.MarkovBlacklistDao;
import dev.jojofr.joseta.database.daos.MessageDao;
import dev.jojofr.joseta.database.daos.UserDao;
import dev.jojofr.joseta.database.entities.ConfigurationEntity;
import dev.jojofr.joseta.database.entities.LeaderboardEntry;
import dev.jojofr.joseta.entities.GuildConfiguration;
import dev.jojofr.joseta.entities.GuildStatsCache;
import net.dv8tion.jda.api.entities.emoji.Emoji;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class BotCache {
    private static final ConcurrentHashMap<Long, GuildConfiguration> guildConfigurations = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Long, GuildStatsCache> guildStatsCaches = new ConcurrentHashMap<>();
    
    public static final Emoji CHECK_EMOJI, CROSS_EMOJI, AUTO_RESPONSE_EMOJI;
    
    static {
        boolean debug = JosetaBot.debug;
        
        //                                                    Debug Emoji ID         Production Emoji ID
        CHECK_EMOJI = Emoji.fromCustom("yes", debug ? 1459377029328801832L : 1451286173791031337L, false);
        CROSS_EMOJI = Emoji.fromCustom("no", debug ? 1459377027747680266L : 1451286184817987719L, false);
        AUTO_RESPONSE_EMOJI = Emoji.fromCustom("doyouknowtheway", debug ? 1533590589705289960L : 1533590364080832703L, false);
    }
    
    public static GuildConfiguration getGuildConfiguration(long guildId) {
        return guildConfigurations.computeIfAbsent(guildId, id -> {
            ConfigurationEntity config = Database.withExtension(ConfigurationDao.class, dao -> dao.getByGuildId(id));
            if (config == null) {
                config = new ConfigurationEntity(id);
                
                ConfigurationEntity finalConfig = config;
                Database.useExtension(ConfigurationDao.class, dao -> dao.upsert(finalConfig));
            }
            
            GuildConfiguration guildConfig = new GuildConfiguration(config);
            guildConfig.markovBlacklistIds = Database.withExtension(MarkovBlacklistDao.class, dao -> dao.getAllIds(id));
            
            return guildConfig;
        });
    }
    
    public static ConfigurationEntity getConfiguration(long guildId) { return getGuildConfiguration(guildId).configuration; }
    
    public static void putGuildConfiguration(long guildId, GuildConfiguration guildConfig) { guildConfigurations.put(guildId, guildConfig); }
    public static void removeGuildConfiguration(long guildId) { guildConfigurations.remove(guildId); }
    
    private static final long EXTRA_EXCLUDED_CHANNEL_ID = 1534307776963022848L;
    
    public static long[] getStatsExcludedChannelIds(long guildId) {
        ConfigurationEntity config = getConfiguration(guildId);
        return Stream.of(config.countingChannelId, config.countingSpecialChannelId, EXTRA_EXCLUDED_CHANNEL_ID)
             .filter(Objects::nonNull)
             .mapToLong(Long::longValue)
             .toArray();
    }
    
    public static GuildStatsCache getGuildStatsCache(long guildId) {
        return guildStatsCaches.computeIfAbsent(guildId, id ->
            Database.withHandle(handle -> {
                long[] excludedChannels = getStatsExcludedChannelIds(id);
                
                int totalMessages = handle.attach(MessageDao.class).getGuildMessageCountExcludingChannels(guildId, excludedChannels);
                long totalVoiceTime = handle.attach(UserDao.class).getTotalTimeVoice(guildId);
                List<LeaderboardEntry> messageLeaderboard = handle.attach(MessageDao.class).getMessageLeaderboard(guildId, 50, 0, excludedChannels);
                List<LeaderboardEntry> voiceLeaderboard = handle.attach(UserDao.class).getVoiceLeaderboard(guildId, 50, 0);
                List<LeaderboardEntry> countingLeaderboard = handle.attach(UserDao.class).getCountingLeaderboard(guildId, 50, 0);
                List<LeaderboardEntry> countingSpecialLeaderboard = handle.attach(UserDao.class).getCountingSpecialLeaderboard(guildId, 50, 0);
                
                return new GuildStatsCache(id, totalMessages, totalVoiceTime, messageLeaderboard, voiceLeaderboard, countingLeaderboard, countingSpecialLeaderboard);
            })
        );
    }
    
    public static void checkExpiredStatsCache(int expirationSeconds) {
        Instant expiration = Instant.now().minusSeconds(expirationSeconds);
        
        guildStatsCaches.entrySet().removeIf(entry ->
            entry.getValue() == null || entry.getValue().timestamp.isBefore(expiration)
        );
    }
}
