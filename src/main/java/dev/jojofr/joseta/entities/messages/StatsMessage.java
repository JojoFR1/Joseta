package dev.jojofr.joseta.entities.messages;

import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.MessageDao;
import dev.jojofr.joseta.database.daos.UserDao;
import dev.jojofr.joseta.database.entities.ConfigurationEntity;
import dev.jojofr.joseta.database.entities.UserEntity;
import dev.jojofr.joseta.utils.BotCache;
import dev.jojofr.joseta.utils.TimeUtils;
import net.dv8tion.jda.api.entities.User;

import java.awt.*;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

public class StatsMessage {
    public final ConfigurationEntity config;
    
    public boolean isGlobal = false;
    public int currentPage = 0;
    private int lastMessagePage = 0;
    private int lastVoicePage = 0;
    private int lastCountingPage = 0;
    private int lastCountingSpecialPage = 0;
    public char leaderboardType = 'm';
    public Color color;
    
    public long guildId;
    public long userId;
    public long botId;
    
    private UserEntity dbUser;
    
    public int messageCount = 0;
    public final Instant timestamp;
    
    public StatsMessage(long guildId, User user, long botId) {
        this.guildId = guildId;
        this.userId = user.getIdLong();
        this.botId = botId;
        
        this.config = BotCache.getConfiguration(guildId);
        this.timestamp = Instant.now();
    }
    
    public static CompletableFuture<StatsMessage> createAsync(long guildId, User user, long botId) {
        StatsMessage message = new StatsMessage(guildId, user, botId);
        
        long[] excludedChannels = BotCache.getStatsExcludedChannelIds(guildId);
        
        CompletableFuture<Color> colorFuture = user.retrieveProfile().submit().thenApply(User.Profile::getAccentColor);
        
        CompletableFuture<Void> dbFuture = CompletableFuture.runAsync(() -> {
            UserDao userDao = Database.users();
            message.dbUser = userDao.getById(message.userId, guildId);
            message.lastVoicePage = (userDao.getMemberCountWithVoiceInGuild(guildId) - 1) / 10;
            
            MessageDao messageDao = Database.messages();
            message.messageCount = messageDao.getMemberMessageCountExcludingChannels(message.userId, guildId, excludedChannels);
            
            message.lastMessagePage = (messageDao.getAmountOfMembersWithMessages(guildId, excludedChannels) - 1) / 10;
            
            message.lastCountingPage = (userDao.getMemberCountWithCountingSuccessInGuild(guildId) - 1) / 10;
            message.lastCountingSpecialPage = (userDao.getMemberCountWithCountingSpecialSuccessInGuild(guildId) - 1) / 10;
        }, Database.getExecutor());
        
        return colorFuture.thenCombine(dbFuture, (color, ignored) -> {
            message.color = color;
            return message;
        });
    }
    
    public String getVoiceTime() { return dbUser == null ? "0s" : TimeUtils.formatTime(dbUser.timeVoice() / 1000); }
    public int getCountingSuccess() { return dbUser == null ? 0 : dbUser.countingSuccess(); }
    public int getCountingFail() { return dbUser == null ? 0 : dbUser.countingFail(); }
    public int getCountingSpecialSuccess() { return dbUser == null ? 0 : dbUser.countingSpecialSuccess(); }
    public int getCountingSpecialFail() { return dbUser == null ? 0 : dbUser.countingSpecialFail(); }
    
    
    public double getSuccessRate(int success, int failures) {
        if (success + failures == 0) return 0;
        return (double) success / (success + failures) * 100;
    }
    
    public void previousPage() {
        if (currentPage > 0) currentPage--;
    }
    
    public void nextPage() {
        if (currentPage < getLastPage()) currentPage++;
    }
    
    public int getLastPage() {
        return switch (leaderboardType) {
            case 'm' -> lastMessagePage;
            case 'v' -> lastVoicePage;
            case 'c' -> lastCountingPage;
            case 's' -> lastCountingSpecialPage;
            default -> 0;
        };
    }
}
