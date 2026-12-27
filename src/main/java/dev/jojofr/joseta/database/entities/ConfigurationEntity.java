package dev.jojofr.joseta.database.entities;

import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import org.jdbi.v3.core.mapper.Nested;

import java.lang.reflect.Field;

public record ConfigurationEntity(
    long guildId,
    @Nested("welcome") Welcome welcome,
    @Nested Roles roles,
    @Nested("moderation") Moderation moderation,
    @Nested("counting") Counting counting,
    String rules,
    boolean markovEnabled,
    boolean autoResponseEnabled
) {
    public static ConfigurationEntity create(long guildId) {
        return new ConfigurationEntity(
            guildId,
            new Welcome(false, false, null, "Bienvenue {{user}} !", "**{{userName}}** nous a quitté..."),
            new Roles(null, null, null),
            new Moderation(true, false, null),
            new Counting(false, false, false, null, null),
            "",
            false,
            false
        );
    }
    
    public ConfigurationEntity withWelcome(Welcome welcome) { return new ConfigurationEntity(guildId, welcome, roles, moderation, counting, rules, markovEnabled, autoResponseEnabled); }
    public ConfigurationEntity withRoles(Roles roles) { return new ConfigurationEntity(guildId, welcome, roles, moderation, counting, rules, markovEnabled, autoResponseEnabled); }
    public ConfigurationEntity withModeration(Moderation moderation) { return new ConfigurationEntity(guildId, welcome, roles, moderation, counting, rules, markovEnabled, autoResponseEnabled); }
    public ConfigurationEntity withCounting(Counting counting) { return new ConfigurationEntity(guildId, welcome, roles, moderation, counting, rules, markovEnabled, autoResponseEnabled); }
    public ConfigurationEntity withRules(String rules) { return new ConfigurationEntity(guildId, welcome, roles, moderation, counting, rules, markovEnabled, autoResponseEnabled); }
    public ConfigurationEntity withMarkovEnabled(boolean markovEnabled) { return new ConfigurationEntity(guildId, welcome, roles, moderation, counting, rules, markovEnabled, autoResponseEnabled); }
    public ConfigurationEntity withAutoResponseEnabled(boolean autoResponseEnabled) { return new ConfigurationEntity(guildId, welcome, roles, moderation, counting, rules, markovEnabled, autoResponseEnabled); }
    
    public record Welcome(boolean enabled, boolean imageEnabled, Long channelId, String joinMessage, String leaveMessage) {
        public Welcome withEnabled(boolean enabled) { return new Welcome(enabled, imageEnabled, channelId, joinMessage, leaveMessage); }
        public Welcome withImageEnabled(boolean imageEnabled) { return new Welcome(enabled, imageEnabled, channelId, joinMessage, leaveMessage); }
        public Welcome withChannelId(Long channelId) { return new Welcome(enabled, imageEnabled, channelId, joinMessage, leaveMessage); }
        public Welcome withJoinMessage(String joinMessage) { return new Welcome(enabled, imageEnabled, channelId, joinMessage, leaveMessage); }
        public Welcome withLeaveMessage(String leaveMessage) { return new Welcome(enabled, imageEnabled, channelId, joinMessage, leaveMessage); }
    }
    
    /** These columns share no prefix, so they keep their full names here. */
    public record Roles(Long joinRoleId, Long joinRoleBotId, Long roleVerifiedId) {
        public Roles withJoinRoleId(Long joinRoleId) { return new Roles(joinRoleId, joinRoleBotId, roleVerifiedId); }
        public Roles withJoinRoleBotId(Long joinRoleBotId) { return new Roles(joinRoleId, joinRoleBotId, roleVerifiedId); }
        public Roles withRoleVerifiedId(Long roleVerifiedId) { return new Roles(joinRoleId, joinRoleBotId, roleVerifiedId); }
    }
    
    public record Moderation(boolean enabled, boolean honeypotEnabled, Long honeypotChannelId) {
        public Moderation withEnabled(boolean enabled) { return new Moderation(enabled, honeypotEnabled, honeypotChannelId); }
        public Moderation withHoneypotEnabled(boolean honeypotEnabled) { return new Moderation(enabled, honeypotEnabled, honeypotChannelId); }
        public Moderation withHoneypotChannelId(Long honeypotChannelId) { return new Moderation(enabled, honeypotEnabled, honeypotChannelId); }
    }
    
    public record Counting(boolean enabled, boolean commentsEnabled, boolean penaltyEnabled, Long channelId, Long specialChannelId) {
        public Counting withEnabled(boolean enabled) { return new Counting(enabled, commentsEnabled, penaltyEnabled, channelId, specialChannelId); }
        public Counting withCommentsEnabled(boolean commentsEnabled) { return new Counting(enabled, commentsEnabled, penaltyEnabled, channelId, specialChannelId); }
        public Counting withPenaltyEnabled(boolean penaltyEnabled) { return new Counting(enabled, commentsEnabled, penaltyEnabled, channelId, specialChannelId); }
        public Counting withChannelId(Long channelId) { return new Counting(enabled, commentsEnabled, penaltyEnabled, channelId, specialChannelId); }
        public Counting withSpecialChannelId(Long specialChannelId) { return new Counting(enabled, commentsEnabled, penaltyEnabled, channelId, specialChannelId); }
    }
}
