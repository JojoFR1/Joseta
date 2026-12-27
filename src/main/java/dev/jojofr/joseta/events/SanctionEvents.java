package dev.jojofr.joseta.events;

import dev.jojofr.joseta.annotations.EventModule;
import dev.jojofr.joseta.annotations.types.EventHandler;
import dev.jojofr.joseta.commands.ModerationCommands;
import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.SanctionDao;
import dev.jojofr.joseta.database.entities.SanctionEntity;
import dev.jojofr.joseta.database.helper.SanctionDatabase;
import dev.jojofr.joseta.utils.DiscordTimestamp;
import net.dv8tion.jda.api.audit.ActionType;
import net.dv8tion.jda.api.audit.AuditLogEntry;
import net.dv8tion.jda.api.audit.AuditLogKey;
import net.dv8tion.jda.api.audit.TargetType;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.guild.GuildAuditLogEntryCreateEvent;
import net.dv8tion.jda.api.events.guild.GuildBanEvent;
import net.dv8tion.jda.api.events.guild.GuildUnbanEvent;

import java.time.Instant;
import java.time.OffsetDateTime;

@EventModule
public class SanctionEvents {
    
    @EventHandler
    public void onGuildAuditLogEntryCreate(GuildAuditLogEntryCreateEvent event) {
        AuditLogEntry entry = event.getEntry();
        if (entry.getType() != ActionType.MEMBER_UPDATE || entry.getTargetType() != TargetType.MEMBER || entry.getChangeByKey(AuditLogKey.MEMBER_TIME_OUT) == null) return;
        
        if (entry.getReason() != null && entry.getReason().startsWith("JstaDNR") && entry.getReason().endsWith("JstaDNR")) return;
        
        String timeOutEndDate = entry.getChangeByKey(AuditLogKey.MEMBER_TIME_OUT).getNewValue();
        if (timeOutEndDate == null) {
            Database.useExtension(SanctionDao.class, dao ->
                dao.setLatestUserSanctionByTypeAsExpired(entry.getGuild().getIdLong(), entry.getTargetIdLong(), SanctionEntity.SanctionType.TIMEOUT));
            return;
        }
        
        Member member = event.getGuild().getMemberById(entry.getTargetIdLong());
        if (member == null) return;
        User user = member.getUser();
        String reason = entry.getReason() == null ? "Aucun motif fourni." : entry.getReason();
        ModerationCommands.PendingSanction pending = ModerationCommands.pendingSanctions.remove(user.getIdLong() + ":timeout");
        long moderatorId = pending != null ? pending.moderatorId() : entry.getUserIdLong();
        long timeOutEnd = OffsetDateTime.parse(timeOutEndDate).toInstant().getEpochSecond();
        
        user.openPrivateChannel().queue(
            channel -> channel.sendMessage("Vous avez été mis en timeout sur le serveur **`" + event.getGuild().getName() + "`** par <@" +  moderatorId +
                "> pour la raison suivante : " + reason + ".\nCette sanction expirera dans: " + DiscordTimestamp.from(timeOutEnd).relative() +
                ".\n\n-# ***Ceci est un message automatique. Toutes contestations doivent se faire avec le modérateur responsable.***"
            ).queue()
        );
        
        SanctionDatabase.addSanction(SanctionEntity.SanctionType.TIMEOUT, user, moderatorId, event.getGuild().getIdLong(), reason, timeOutEnd - Instant.now().getEpochSecond());
    }
    
    // TODO handle kick
    // @EventHandler
    // public void onMemberLeave(GuildMemberRemoveEvent event) {
    //     event.getGuild().retrieveAuditLogs().type(ActionType.KICK).limit(1).queue(
    //         entries -> {
    //             if (entries.isEmpty()) return;
    //             AuditLogEntry entry = entries.getFirst();
    //
    //             if (entry.getTargetIdLong() != event.getUser().getIdLong()) return;
    //
    //             String reason = entry.getReason() == null ? "Aucun motif fourni." : entry.getReason();
    //             long moderatorId = ModerationCommands.pendingSanctions.getOrDefault(event.getUser().getIdLong() + ":kick", entry.getUserIdLong());
    //
    //             event.getUser().openPrivateChannel().queue(
    //                 channel -> channel.sendMessage(
    //                     "Vous avez été expulsé du serveur **`" + event.getGuild().getName() + "`** par <@" + moderatorId +
    //                         "> pour la raison suivante : " + reason + ".\n\n-# ***Ceci est un message automatique. Toutes contestations doivent se faire avec le modérateur responsable.***"
    //                 ).queue()
    //             );
    //
    //             SanctionDatabase.addSanction(SanctionEntity.SanctionType.KICK, event.getUser(), moderatorId, event.getGuild().getIdLong(), reason, -1);
    //             ModerationCommands.pendingSanctions.remove(event.getUser().getIdLong() + ":kick");
    //         }
    //     );
    // }
    
    @EventHandler
    public void onGuildBan(GuildBanEvent event) {
        event.getGuild().retrieveAuditLogs().type(ActionType.BAN).limit(1).queue(
            entries -> {
                if (entries.isEmpty()) return;
                AuditLogEntry entry = entries.getFirst();
                
                if (entry.getReason() != null && entry.getReason().startsWith("JstaDNR") && entry.getReason().endsWith("JstaDNR")) return;
                
                if (entry.getTargetIdLong() != event.getUser().getIdLong()) return;
                
                String reason = entry.getReason() == null ? "Aucun motif fourni." : entry.getReason();
                ModerationCommands.PendingSanction pending = ModerationCommands.pendingSanctions.remove(event.getUser().getIdLong() + ":ban");
                long moderatorId = pending != null ? pending.moderatorId() : entry.getUserIdLong();
                long duration = pending != null ? pending.durationSeconds() : -1;
                String expiration = duration > 0 ? "Cette sanction expirera dans: " + DiscordTimestamp.now(duration).relative() + "." : "Cette sanction n'expirera pas automatiquement.";
                
                event.getUser().openPrivateChannel().queue(
                    channel -> channel.sendMessage(
                        "Vous avez été banni sur le serveur **`" + event.getGuild().getName() + "`** par <@" + moderatorId +
                            "> pour la raison suivante : " + reason + ".\n" + expiration +
                            "\n\n-# ***Ceci est un message automatique. Toutes contestations doivent se faire avec le modérateur responsable.***"
                    ).queue()
                );
                
                SanctionDatabase.addSanction(SanctionEntity.SanctionType.BAN, event.getUser(), moderatorId, event.getGuild().getIdLong(), reason, duration);
            }
        );
    }
    
    @EventHandler
    public void onGuildUnban(GuildUnbanEvent event) {
        // A user can't have 2 bans active at the same time.
        Database.useExtension(SanctionDao.class, dao ->
            dao.setLatestUserSanctionByTypeAsExpired(event.getGuild().getIdLong(), event.getUser().getIdLong(), SanctionEntity.SanctionType.BAN));
    }
}
