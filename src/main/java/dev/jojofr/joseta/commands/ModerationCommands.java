package dev.jojofr.joseta.commands;

import dev.jojofr.joseta.annotations.InteractionModule;
import dev.jojofr.joseta.annotations.types.Option;
import dev.jojofr.joseta.annotations.types.interaction.Interaction;
import dev.jojofr.joseta.annotations.types.interaction.SlashCommandInteraction;
import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.SanctionDao;
import dev.jojofr.joseta.database.daos.UserDao;
import dev.jojofr.joseta.database.entities.ConfigurationEntity;
import dev.jojofr.joseta.database.entities.SanctionEntity;
import dev.jojofr.joseta.database.entities.UserEntity;
import dev.jojofr.joseta.database.helper.SanctionDatabase;
import dev.jojofr.joseta.entities.messages.ModlogMessage;
import dev.jojofr.joseta.utils.BotCache;
import dev.jojofr.joseta.utils.DiscordTimestamp;
import dev.jojofr.joseta.utils.Log;
import dev.jojofr.joseta.utils.TimeUtils;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.entities.channel.unions.MessageChannelUnion;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.exceptions.ErrorHandler;
import net.dv8tion.jda.api.requests.ErrorResponse;
import net.dv8tion.jda.api.utils.TimeUtil;

import java.awt.*;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

@InteractionModule
public class ModerationCommands {
    private static final int SANCTION_PER_PAGE = 5;
    public static final Map<Long, ModlogMessage> modlogMessages = new ConcurrentHashMap<>();
    public record PendingSanction(long moderatorId, long durationSeconds) {}
    public static final Map<String, PendingSanction> pendingSanctions = new ConcurrentHashMap<>();
    
    @SlashCommandInteraction(name = "modlog", description = "Obtient l'historique de modérations d'un membre.", permissions = Permission.MODERATE_MEMBERS)
    public void modlog(SlashCommandInteractionEvent event,
                       @Option(description = "L'utilisateur dont vous voulez voir l'historique de modération.") User user)
    {
        if (user == null) user = event.getUser();
        
        long userId = user.getIdLong();
        UserEntity userDb = Database.withExtension(UserDao.class, dao -> dao.getById(userId, event.getGuild().getIdLong()));
        if (userDb == null || userDb.sanctionCount == 0) {
            event.reply("Aucun historique de modération trouvé pour " + user.getEffectiveName() + ".").setEphemeral(true).queue();
            return;
        }

        // Integer division always floors the result, so we add 1 if there's a remainder to ceil the value
        int lastPage = userDb.sanctionCount / SANCTION_PER_PAGE + (userDb.sanctionCount % SANCTION_PER_PAGE == 0 ? 0 : 1);

        // The user SHOULD have at least one sanction, but just in case
        MessageEmbed embed = generateEmbed(event.getGuild(), user, 1, lastPage);
        if (embed == null) {
            event.reply("Aucun historique de modération trouvé pour " + user.getEffectiveName() + ".").setEphemeral(true).queue();
            return;
        }
        
        // Need this because Java is doing Java things
        User finalUser = user;
        event.replyEmbeds(embed).setComponents(getModlogButtons(1, lastPage)).queue(
            hook -> modlogMessages.put(hook.getCallbackResponse().getMessage().getIdLong(), new ModlogMessage(finalUser, lastPage))
        );
    }
    
    private MessageEmbed generateEmbed(Guild guild, User user, int currentPage, int lastPage) {
        // Sort from newest to oldest
        List<SanctionEntity> sanctions = Database.withExtension(SanctionDao.class, dao ->
            dao.getByUserId(guild.getIdLong(), user.getIdLong(), (currentPage - 1) * SANCTION_PER_PAGE, SANCTION_PER_PAGE));
        
        if (sanctions.isEmpty()) return null;
        
        EmbedBuilder embedBuilder = new EmbedBuilder()
            .setTitle("Historique de modération de " + user.getEffectiveName() + " ┃ Page "+ currentPage +"/"+ lastPage)
            .setColor(Color.BLUE)
            .setFooter(guild.getName(), guild.getIconUrl())
            .setTimestamp(Instant.now());
        
        StringBuilder description = new StringBuilder();
        for (SanctionEntity sanction : sanctions) {
            description.append("### ").append(sanction.type).append(" - #").append(sanction.getSanctionId());
            if (sanction.isExpired) description.append(" (Expirée)");
            
            description.append("\n>    - Modérateur: ");
            
            if (sanction.moderatorId == 0) description.append("Inconnu.");
            else description.append("<@").append(sanction.moderatorId).append("> (`").append(sanction.moderatorId).append("`)");
            
            description.append("\n>    - Raison: ").append(sanction.reason.replace("\n", "\n>      "))
                .append("\n>    - Date: ").append(DiscordTimestamp.from(sanction.createdAt).longFull());
            
            if (sanction.type != SanctionEntity.SanctionType.KICK && sanction.expiresAt != null && !sanction.isPermanent) description.append("\n>    - Expire: ").append(DiscordTimestamp.from(sanction.expiresAt).longFull());
            description.append("\n");
        }
        
        embedBuilder.setDescription(description.toString());
        return embedBuilder.build();
    }
    
    @Interaction(id = "moderation:modlog:page:*")
    public void modlogPage(ButtonInteractionEvent event) {
        ModlogMessage modlogMessage = modlogMessages.get(event.getMessageIdLong());
        // Check if the modlogMessage exists and if the timestamp is still valid (15 minutes)
        if (modlogMessage == null || Instant.now().isAfter(modlogMessage.timestamp.plusSeconds(15 * 60))) {
            event.reply("Cette interaction a expiré. Veuillez réutiliser la commande pour obtenir un nouvel historique de modération.").setEphemeral(true).queue();
            
            // Remove the button from the message
            event.getMessage().editMessageComponents().queue();
            modlogMessages.remove(event.getMessageIdLong());
            return;
        }

        String eventId = event.getComponentId();
        int currentPage = eventId.endsWith("first") ? 1
                        : eventId.endsWith("prev")  ? modlogMessage.previousPage()
                        : eventId.endsWith("next")  ? modlogMessage.nextPage()
                        : modlogMessage.lastPage;
        
        event.editMessageEmbeds(generateEmbed(event.getGuild(), modlogMessage.user, currentPage, modlogMessage.lastPage))
            .setComponents(getModlogButtons(currentPage, modlogMessage.lastPage)).queue();
    }
    
    private ActionRow getModlogButtons(int currentPage, int lastPage) {
        return ActionRow.of(
            Button.secondary("moderation:modlog:page:first", "⏪").withDisabled(currentPage == 1),
            Button.secondary("moderation:modlog:page:prev", "◀️").withDisabled(currentPage <= 1),
            Button.secondary("moderation:modlog:page:next", "▶️").withDisabled(currentPage >= lastPage),
            Button.secondary("moderation:modlog:page:last", "⏩").withDisabled(currentPage == lastPage)
        );
    }
    
    
    public static final Map<Long, Integer> pendingClear = new ConcurrentHashMap<>();
    
    @SlashCommandInteraction(name = "clear", description = "Supprime un nombre de messages dans le salon actuel.", permissions = Permission.MESSAGE_MANAGE)
    public void clear(SlashCommandInteractionEvent event,
                      @Option(description = "Le nombre de messages à supprimer.", minValue = 1, maxValue = 100, required = true) Integer amount)
    {
        ConfigurationEntity config = BotCache.getConfiguration(event.getGuild().getIdLong());
        
        if (!config.moderationEnabled) {
            event.reply("La modération est désactivée sur ce serveur.").setEphemeral(true).queue();
            return;
        }
        
        MessageChannelUnion channel = event.getChannel();
        if (amount >= 25) {
            event.reply("Vous allez supprimer " + amount + " messages. Êtes-vous sûr ?").setComponents(
                ActionRow.of(Button.success("moderation:clear:confirm", "Confirmer"))
            ).setEphemeral(true).queue(
                hook -> hook.deleteOriginal().queueAfter(10, TimeUnit.SECONDS, v -> pendingClear.remove(channel.getIdLong()))
            );
            
            pendingClear.put(channel.getIdLong(), amount);
        } else {
            try {
                List<Message> messages = channel.getIterableHistory().takeAsync(amount).get();
                if (messages.isEmpty()) {
                    event.reply("Aucun message à supprimer.").setEphemeral(true).queue();
                    return;
                }
                
                channel.purgeMessages(messages);
                event.reply(amount + " messages ont été supprimés.").setEphemeral(true).queue(
                    hook -> hook.deleteOriginal().queueAfter(5, TimeUnit.SECONDS)
                );
            } catch (InterruptedException | ExecutionException e) {
                event.reply("Une erreur est survenue lors de l'exécution de la commande.").setEphemeral(true).queue();
                Log.err("Error while executing a command ('clear').", e);
            }
        }
    }
    
    @Interaction(id = "moderation:clear:confirm")
    public void clearConfirm(ButtonInteractionEvent event) {
        MessageChannelUnion channel = event.getChannel();
        Integer amount = pendingClear.remove(channel.getIdLong());
        if (amount == null) {
            event.reply("Aucune action en attente pour ce salon.").setEphemeral(true).queue();
            return;
        }
        
        try {
            List<Message> messages = channel.getIterableHistory().takeAsync(amount).get();
            if (messages.isEmpty()) {
                event.reply("Aucun message à supprimer.").setEphemeral(true).queue();
                return;
            }
            
            channel.purgeMessages(messages);
            event.reply(amount + " messages ont été supprimés.").setEphemeral(true).queue(
                hook -> hook.deleteOriginal().queueAfter(5, TimeUnit.SECONDS)
            );
        } catch (InterruptedException | ExecutionException e) {
            event.reply("Une erreur est survenue lors de l'exécution de la commande.").setEphemeral(true).queue();
            Log.err("Error while executing a command ('clear').", e);
        }
    }
    
    @SlashCommandInteraction(name = "warn", description = "Averti un membre.", permissions = Permission.MODERATE_MEMBERS)
    public void warn(SlashCommandInteractionEvent event,
                     @Option(description = "Le membre à avertir.", required = true) Member member,
                     @Option(description = "La raison de l'avertissement.") String reason,
                     @Option(description = "La durée avant expiration de l'avertissement (A/Y, M, S/w, j/d, h, m, s). Défaut: 5m") String time)
    {
        if (!check(event, member)) return;
        
        String reasonFinal;
        if (reason == null || reason.isEmpty()) reasonFinal = "Aucun motif fourni.";
        else reasonFinal = reason;
        
        long timeSeconds;
        if (time != null && !time.isEmpty()) timeSeconds = TimeUtils.parseTime(time);
        else timeSeconds = 300; // Default 5 minutes
        event.reply("Le membre a bien été averti.").setEphemeral(true).queue();
        
        member.getUser().openPrivateChannel().queue(
            channel -> channel.sendMessage("Vous avez été averti sur le serveur **`" + event.getGuild().getName() + "`** par " + event.getUser().getAsMention() +
                " pour la raison suivante : " + reasonFinal + ".\nCette sanction expirera dans: " + DiscordTimestamp.now(timeSeconds).relative() +
                "\n\n-# ***Ceci est un message automatique. Toutes contestations doivent se faire avec le modérateur responsable.***"
            ).queue(null, f -> event.getHook().editOriginal("Le membre a bien été averti... mais impossible d'envoyer un message privé à " + member.getAsMention() + ".").queue())
        );
        
        SanctionDatabase.addSanction(SanctionEntity.SanctionType.WARN, member, event.getUser().getIdLong(), reasonFinal, timeSeconds);
    }
    
    @SlashCommandInteraction(name = "unwarn", description = "Retire un avertissement d'un membre.", permissions = Permission.MODERATE_MEMBERS)
    public void unwarn(SlashCommandInteractionEvent event,
                       @Option(description = "Le membre à retirer l'avertissement.", required = true) Member member,
                       @Option(description = "L'identifiant du warn. Le plus récent par défaut.", autoComplete = true) Long warnId)
    {
        event.reply("Fonctionnalité non implémentée pour le moment.").setEphemeral(true).queue();
    }
    
    @SlashCommandInteraction(name = "timeout", description = "Met un membre en timeout.", permissions = Permission.MODERATE_MEMBERS)
    public void timeout(SlashCommandInteractionEvent event,
                        @Option(description = "Le membre à mettre en timeout.", required = true) Member member,
                        @Option(description = "La durée du timeout (A/Y, M, S/w, j/d, h, m, s).") String time,
                        @Option(description = "La raison du timeout.") String reason)
    {
        if (!check(event, member)) return;
        
        long timeSeconds;
        if (time != null && !time.isBlank()) timeSeconds = TimeUtils.parseTime(time);
        else timeSeconds = 300; // Default 5 minutes
        
        if (timeSeconds <= 0 || timeSeconds > TimeUnit.DAYS.toSeconds(Member.MAX_TIME_OUT_LENGTH)) {
            event.reply("La durée du timeout doit être comprise entre 1 seconde et "+ Member.MAX_TIME_OUT_LENGTH +"jours.").setEphemeral(true).queue();
            return;
        }
        
        String reasonFinal;
        if (reason == null || reason.isEmpty()) reasonFinal = "Aucun motif fourni.";
        else reasonFinal = reason;
        
        pendingSanctions.put(member.getIdLong() + ":timeout", new PendingSanction(event.getUser().getIdLong(), timeSeconds));
        member.timeoutFor(timeSeconds, TimeUnit.SECONDS).reason(reasonFinal).queue(
            s -> event.reply("Le membre a bien été mis en timeout.").setEphemeral(true).queue(),
            f -> {
                event.reply("Une erreur est survenue lors de l'exécution de la commande.").setEphemeral(true).queue();
                Log.err("Error while executing a command ('timeout').", f);
                pendingSanctions.remove(member.getIdLong() + ":timeout");
            }
        );
    }
    
    @SlashCommandInteraction(name = "untimeout", description = "Retire un membre du timeout.", permissions = Permission.MODERATE_MEMBERS)
    public void untimeout(SlashCommandInteractionEvent event,
                          @Option(description = "Le membre à retirer du timeout.", required = true) Member member)
    {
        if (!check(event, member)) return;
        
        member.removeTimeout().queue(
            s -> {
                event.reply("Le membre a bien été retiré du timeout.").setEphemeral(true).queue();

                // A member can't have 2 timeout active at the same time.
                Database.useExtension(SanctionDao.class, dao ->
                    dao.setLatestUserSanctionByTypeAsExpired(event.getGuild().getIdLong(), member.getIdLong(), SanctionEntity.SanctionType.TIMEOUT));
            },
            f -> {
                event.reply("Une erreur est survenue lors de l'exécution de la commande.").setEphemeral(true).queue();
                Log.err("Error while executing a command ('untimeout').", f);
            }
        );
    }
    
    @SlashCommandInteraction(name = "kick", description = "Expulse un membre du serveur.", permissions = Permission.KICK_MEMBERS)
    public void kick(SlashCommandInteractionEvent event,
                     @Option(description = "Le membre à expulser.", required = true) Member member,
                     @Option(description = "La raison de l'expulsion.") String reason)
    {
        if (!check(event, member)) return;
        
        String reasonFinal;
        if (reason == null || reason.isEmpty()) reasonFinal = "Aucun motif fourni.";
        else reasonFinal = reason;
        
        member.kick().reason(reasonFinal).queue(
            s -> {
                event.reply("Le membre a bien été expulsé.").setEphemeral(true).queue();
                // pendingSanctions.put(member.getIdLong() + ":kick", event.getUser().getIdLong());
                
                member.getUser().openPrivateChannel().queue(
                    channel -> channel.sendMessage(
                        "Vous avez été expulsé du serveur **`" + event.getGuild().getName() + "`** par " + event.getUser().getAsMention() +
                            " pour la raison suivante : " + reasonFinal + ".\n\n-# ***Ceci est un message automatique. Toutes contestations doivent se faire avec le modérateur responsable.***"
                    ).queue(null, f -> event.getHook().editOriginal("Le membre a bien été expulsé... mais impossible d'envoyer un message privé à " + member.getAsMention() + ".").queue())
                );
                
                SanctionDatabase.addSanction(SanctionEntity.SanctionType.KICK, member, event.getUser().getIdLong(), reasonFinal, -1);
            },
            f -> {
                event.reply("Une erreur est survenue lors de l'exécution de la commande.").setEphemeral(true).queue();
                Log.err("Error while executing a command ('kick').", f);
            }
        );
    }
    
    @SlashCommandInteraction(name = "ban", description = "Bannit un membre du serveur.", permissions = Permission.BAN_MEMBERS)
    public void ban(SlashCommandInteractionEvent event,
                    @Option(description = "Le membre à bannir.", required = true) Member member,
                    @Option(description = "La durée du bannissement (inf, A/Y, M, S/w, j/d, h, m, s).") String time,
                    @Option(description = "La période de suppression des messages.") String clearTime,
                    @Option(description = "La raison du bannissement.") String reason)
    {
        if (!check(event, member)) return;
        
        long timeSeconds = -1; // Default permanent
        if (time != null && !time.isEmpty()) timeSeconds = TimeUtils.parseTime(time);
        if (timeSeconds == 0) {
            event.reply("La durée du bannissement est invalide.").setEphemeral(true).queue();
            return;
        }
        
        int clearTimeSeconds = 3600; // Default 1 hour
        if (clearTime != null && !clearTime.isEmpty()) clearTimeSeconds = Math.clamp(TimeUtils.parseTime(clearTime), 0, (int) TimeUnit.DAYS.toSeconds(7));
        
        String reasonFinal;
        if (reason == null || reason.isEmpty()) reasonFinal = "Aucun motif fourni.";
        else reasonFinal = reason;
        
        pendingSanctions.put(member.getIdLong() + ":ban", new PendingSanction(event.getUser().getIdLong(), timeSeconds));
        member.ban(clearTimeSeconds, TimeUnit.SECONDS).reason(reasonFinal).queue(
            s -> event.reply("Le membre a bien été banni.").setEphemeral(true).queue(),
            f -> {
                event.reply("Une erreur est survenue lors de l'exécution de la commande.").setEphemeral(true).queue();
                Log.err("Error while executing a command ('ban').", f);
                pendingSanctions.remove(member.getIdLong() + ":ban");
            }
        );
    }
    
    @SlashCommandInteraction(name = "unban", description = "Débannit un membre du serveur.", permissions = Permission.BAN_MEMBERS)
    public void unban(SlashCommandInteractionEvent event,
                      @Option(description = "L'identifiant du membre à débannir.", required = true, autoComplete = true) String userId)
    {
        if (!BotCache.getConfiguration(event.getGuild().getIdLong()).moderationEnabled) {
            event.reply("La modération est désactivée sur ce serveur.").setEphemeral(true).queue();
            return;
        }
        
        long userIdLong;
        try { userIdLong = Long.parseLong(userId); }
        catch (NumberFormatException e) {
            event.reply("L'identifiant utilisateur fourni est invalide.").setEphemeral(true).queue();
            return;
        }
        
        event.getGuild().unban(UserSnowflake.fromId(userIdLong)).queue(
            s -> event.reply("Le membre a bien été débanni.").setEphemeral(true).queue(),
            new ErrorHandler(f -> {
                event.reply("Une erreur est survenue lors de l'exécution de la commande.").setEphemeral(true).queue();
                Log.err("Error while executing a command ('unban').", f);
            }).handle(ErrorResponse.UNKNOWN_BAN, f -> event.reply("Cet utilisateur n'est pas banni.").setEphemeral(true).queue())
        );
    }
    
    private boolean check(SlashCommandInteractionEvent event, Member member) {
        ConfigurationEntity config = BotCache.getConfiguration(event.getGuild().getIdLong());
        Member executor = event.getMember();
        
        if (!config.moderationEnabled) {
            event.reply("La modération est désactivée sur ce serveur.").setEphemeral(true).queue();
            return false;
        }
        if (member == null) {
            event.reply("Ce membre n'existe pas ou n'est pas présent sur le serveur. Vérifiez que l'identifiant est correct.").setEphemeral(true).queue();
            return false;
        }
        if (executor.equals(member)) {
            event.reply("Ce membre est vous-même, vous ne pouvez pas vous auto-sanctionner").setEphemeral(true).queue();
            return false;
        }
        if (member.getUser().isBot() || member.getUser().isSystem()) {
            event.reply("Ce membre est un robot ou un compte système, vous ne pouvez pas le sanctionner.").setEphemeral(true).queue();
            return false;
        }
        if (member.getRoles().isEmpty() && !executor.getRoles().isEmpty()) {
            return true;
        }
        if (executor.getRoles().isEmpty() || executor.getRoles().getFirst().getPosition() < member.getRoles().getFirst().getPosition()) {
            event.reply("Ce membre a un rôle supérieur au votre, vous ne pouvez pas le sanctionner.").setEphemeral(true).queue();
            return false;
        }
        if (member.isOwner()) {
            event.reply("Ce membre est le propriétaire du serveur, vous ne pouvez pas le sanctionner.").setEphemeral(true).queue();
            return false;
        }
        
        return true;
    }
}
