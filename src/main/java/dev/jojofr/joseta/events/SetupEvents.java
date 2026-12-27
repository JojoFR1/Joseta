package dev.jojofr.joseta.events;

import dev.jojofr.joseta.annotations.EventModule;
import dev.jojofr.joseta.annotations.types.EventHandler;
import dev.jojofr.joseta.annotations.types.EventPriority;
import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.ConfigurationDao;
import dev.jojofr.joseta.database.daos.GuildDao;
import dev.jojofr.joseta.database.daos.MessageDao;
import dev.jojofr.joseta.database.daos.ReminderDao;
import dev.jojofr.joseta.database.entities.ConfigurationEntity;
import dev.jojofr.joseta.database.entities.GuildEntity;
import dev.jojofr.joseta.database.helper.MessageDatabase;
import dev.jojofr.joseta.utils.BotCache;
import dev.jojofr.joseta.utils.Log;
import net.dv8tion.jda.api.events.guild.GuildLeaveEvent;
import net.dv8tion.jda.api.events.guild.GuildReadyEvent;
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent;
import net.dv8tion.jda.api.events.guild.update.GuildUpdateIconEvent;

@EventModule
public class SetupEvents {
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onGuildReady(GuildReadyEvent event) {
        Log.info("Connected to guild: {} (ID: {})", event.getGuild().getName(), event.getGuild().getIdLong());
        
        GuildEntity guildEntity = Database.withExtension(GuildDao.class, dao -> dao.getById(event.getGuild().getIdLong()));
        if (guildEntity == null) {
            Log.info("New guild detected. Creating database entries for guild: {} (ID: {})", event.getGuild().getName(), event.getGuild().getIdLong());
            
            Database.useExtension(GuildDao.class, dao -> dao.upsert(new GuildEntity(event.getGuild())));
            Database.useExtension(ConfigurationDao.class, dao -> dao.upsert(new ConfigurationEntity(event.getGuild().getIdLong())));
            MessageDatabase.populateGuildMessages(event.getGuild()).exceptionally(throwable -> {
                Log.err("Failed to populate new guild: {} (ID: {})", throwable, event.getGuild().getName(), event.getGuild().getIdLong());
                return null;
            });
        } else {
            MessageDatabase.populateGuildMessages(event.getGuild(), true).exceptionally(throwable -> {
                Log.err("Failed to populate missed messages for guild: {} (ID: {})", throwable, event.getGuild().getName(), event.getGuild().getIdLong());
                return null;
            });
        }
        
        BotCache.getGuildConfiguration(event.getGuild().getIdLong()).updateAccentColor(event.getGuild());
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onGuildLeave(GuildLeaveEvent event) {
        long guildId = event.getGuild().getIdLong();
        Log.info("Left guild: {} (ID: {})", event.getGuild().getName(), guildId);
        
        Database.useExtension(GuildDao.class, dao -> dao.delete(guildId));
        BotCache.removeGuildConfiguration(guildId);
    }
    
    @EventHandler
    public void onGuildMemberRemove(GuildMemberRemoveEvent event) {
        long userId = event.getUser().getIdLong();
        long guildId = event.getGuild().getIdLong();
        Database.queueMessageWrite("clean the data of  a member who left", handle -> handle.useTransaction(transaction -> {
            transaction.attach(MessageDao.class).clearMarkovContent(userId, guildId);
            transaction.attach(ReminderDao.class).deleteByUserId(userId, guildId);
        }));
    }
    
    @EventHandler
    public void onGuildUpdateIcon(GuildUpdateIconEvent event) {
        BotCache.getGuildConfiguration(event.getGuild().getIdLong()).updateAccentColor(event.getGuild());
    }
}
