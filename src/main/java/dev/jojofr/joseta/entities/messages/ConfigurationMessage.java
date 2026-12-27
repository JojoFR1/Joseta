package dev.jojofr.joseta.entities.messages;

import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.MarkovBlacklistDao;
import dev.jojofr.joseta.database.entities.ConfigurationEntity;
import dev.jojofr.joseta.entities.GuildConfiguration;
import dev.jojofr.joseta.utils.BotCache;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.function.UnaryOperator;

public class ConfigurationMessage {
    public volatile ConfigurationEntity configuration;
    public Set<Long> pendingMarkovUserBlacklist;
    public Set<Long> pendingMarkovRoleBlacklist;
    public Set<Long> pendingMarkovChannelBlacklist;
    
    public boolean hasChanged = false;
    public boolean hasMarkovBlacklistChanged = false;
    public boolean isMainMenu = true;
    
    public Long currentRulesChannelId = null;
    public final Instant timestamp;
    
    public ConfigurationMessage(long guildId, Instant timestamp) {
        this.configuration = BotCache.getConfiguration(guildId);
        
        this.pendingMarkovUserBlacklist = new HashSet<>();
        this.pendingMarkovRoleBlacklist = new HashSet<>();
        this.pendingMarkovChannelBlacklist = new HashSet<>();
        
        this.pendingMarkovUserBlacklist = new HashSet<>(Database.markovBlacklist().getIds(guildId, MarkovBlacklistDao.EntityType.USER));
        this.pendingMarkovRoleBlacklist = new HashSet<>(Database.markovBlacklist().getIds(guildId, MarkovBlacklistDao.EntityType.ROLE));
        this.pendingMarkovChannelBlacklist = new HashSet<>(Database.markovBlacklist().getIds(guildId, MarkovBlacklistDao.EntityType.CHANNEL));
        
        this.timestamp = timestamp;
    }
    
    public synchronized void update(UnaryOperator<ConfigurationEntity> change) {
        configuration = change.apply(configuration);
        hasChanged = true;
    }
}
