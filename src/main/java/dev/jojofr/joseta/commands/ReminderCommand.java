package dev.jojofr.joseta.commands;

import dev.jojofr.joseta.annotations.InteractionModule;
import dev.jojofr.joseta.annotations.types.Option;
import dev.jojofr.joseta.annotations.types.interaction.Interaction;
import dev.jojofr.joseta.annotations.types.interaction.SlashCommandInteraction;
import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.ReminderDao;
import dev.jojofr.joseta.database.entities.ReminderEntity;
import dev.jojofr.joseta.database.helper.MessageDatabase;
import dev.jojofr.joseta.entities.GuildUserKey;
import dev.jojofr.joseta.entities.messages.ReminderListMessage;
import dev.jojofr.joseta.events.ScheduledEvents;
import dev.jojofr.joseta.utils.DiscordTimestamp;
import dev.jojofr.joseta.utils.TimeUtils;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.checkbox.Checkbox;
import net.dv8tion.jda.api.components.collapsible.Collapsible;
import net.dv8tion.jda.api.components.collapsible.CollapsibleItem;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.menu.MenuActionItem;
import net.dv8tion.jda.api.components.overflowmenu.OverflowMenu;
import net.dv8tion.jda.api.components.overflowmenu.OverflowMenuGroup;
import net.dv8tion.jda.api.components.section.Section;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.GenericInteractionCreateEvent;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.GenericComponentInteractionCreateEvent;
import net.dv8tion.jda.api.events.interaction.component.MenuActionItemInteractionEvent;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;
import net.dv8tion.jda.api.modals.Modal;

import java.awt.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@InteractionModule
public class ReminderCommand {
    
    @SlashCommandInteraction(name = "reminder add", description = "Ajouter un rappel pour plus tard.")
    public void reminderAdd(SlashCommandInteractionEvent event,
                            @Option(description = "Le message du rappel.", required = true) String message,
                            @Option(description = "Le temps avant d'envoyer le rappel (A/Y, M, S/w, j/d, H/h, m). Incompatible avec les options date.") String remindAfter,
                            @Option(description = "L'année d'envoi du rappel. Par défaut: cette année. Incompatible avec 'remindAfter'.") Integer year,
                            @Option(description = "Le mois d'envoi du rappel (1-12). Par défaut: ce mois-ci. Incompatible avec 'remindAfter'.", minValue = 1, maxValue = 12) Integer month,
                            @Option(description = "Le jour d'envoi du rappel (1-31). Par défaut: aujourd'hui. Incompatible avec 'remindAfter'.",minValue = 1, maxValue = 31) Integer day,
                            @Option(description = "L'heure d'envoi du rappel (0-23). Par défaut: l'heure actuelle. Incompatible avec 'remindAfter'.", minValue = 0, maxValue = 23) Integer hour,
                            @Option(description = "La minute d'envoi du rappel (0-59). Par défaut: la minute actuelle. Incompatible avec 'remindAfter'.", minValue = 0, maxValue = 59) Integer minute,
                            @Option(description = "Le temps avant de répéter le rappel (A/Y, M, S/w, j/d, H/h, m). Si vide, aucune répétition.") String repeatTime,
                            @Option(description = "Si le rappel doit être envoyé en MP (par défaut dans le canal).") Boolean dm)
    {
        if (dm == null) dm = false;
        boolean repeat = repeatTime != null;
        
        ZoneId parisZone = ZoneId.of("Europe/Paris");
        LocalDateTime now = LocalDateTime.now(parisZone);
        LocalDateTime remindAt;
        if (remindAfter != null && !remindAfter.isEmpty()) remindAt = now.plusSeconds(TimeUtils.parseTime(remindAfter));
        else
            remindAt = LocalDateTime.of(
                year   != null ? year   : now.getYear(),
                month  != null ? month  : now.getMonthValue(),
                day    != null ? day    : now.getDayOfMonth(),
                hour   != null ? hour   : now.getHour(),
                minute != null ? minute : now.getMinute()
            );
        
        if (remindAt.isBefore(now.plusMinutes(5))) {
            event.reply("Le rappel doit être défini pour une date future d'au moins 5 minutes.").setEphemeral(true).queue();
            return;
        }
        
        String noMentions = MessageDatabase.NO_MENTIONS_PATTERN.matcher(message).replaceAll("");
        String noUrl = MessageDatabase.NO_URL_PATTERN.matcher(noMentions).replaceAll("");
        message = noUrl.replace("`", "").replace("\\", "");
        
        long userId = event.getUser().getIdLong();
        if (message.length() > ScheduledEvents.REMINDER_MAX_MESSAGE_LENGTH - String.valueOf(userId).length()) {
            event.reply("Le message de rappel est trop long. La longueur maximale est de " + (Message.MAX_CONTENT_LENGTH - ScheduledEvents.REMINDER_PREMESSAGE.length()) + " caractères.").setEphemeral(true).queue();
            return;
        }
        
        ReminderEntity reminder = new ReminderEntity(event.getGuild().getIdLong(), event.getChannelIdLong(), userId, message, remindAt.atZone(parisZone).toInstant(), repeat ? TimeUtils.parseTime(repeatTime) : -1, dm, repeat);
        Database.useExtension(ReminderDao.class, dao -> dao.insert(reminder));
        
        DiscordTimestamp timestamp = DiscordTimestamp.from(reminder.remindAt);
        event.reply("⏰ Votre rappel a été ajouté pour le " + timestamp.longFull() + " (" + timestamp.relative() + ")."
            + (repeat ? " Il sera répété tous les " + TimeUtils.formatTime(reminder.repeatAfter, true) + "." : "")
            + (dm ? " Il vous sera envoyé en message privé." : "")).setEphemeral(true).queue();
        
        if (dm) {
            event.getUser().openPrivateChannel().queue(
                privateChannel -> {
                    if (!privateChannel.canTalk()) {
                        event.getHook().sendMessage("⚠️ Je n'ai pas pu vous envoyer de message privé pour votre rappel. Veuillez vérifier que je peux vous envoyer des messages privés.").setEphemeral(true).queue();
                        return;
                    }
                    
                    privateChannel.sendMessage("⏰ Nouveau rappel ajouté pour le " + timestamp.longFull() + " (" + timestamp.relative() + "). Il vous sera envoyé ici.").queue();
                },
                fail -> event.getHook().sendMessage("⚠️ Je n'ai pas pu vous envoyer de message privé pour votre rappel. Veuillez vérifier que je peux vous envoyer des messages privés.").setEphemeral(true).queue()
            );
        }
    }
    
    
    private static final int REMINDER_PER_PAGE = 5;
    public static final Map<GuildUserKey, ReminderListMessage> reminderListMessages = new ConcurrentHashMap<>();
    
    @SlashCommandInteraction(name = "reminder list", description = "Liste vos rappels.")
    public void reminderList(SlashCommandInteractionEvent event) {
        List<ReminderEntity> reminders = Database.withExtension(ReminderDao.class, dao -> dao.getByUserId(event.getGuild().getIdLong(), event.getUser().getIdLong()));
        
        if (reminders.isEmpty()) {
            event.reply("Vous n'avez aucun rappel actif.").setEphemeral(true).queue();
            return;
        }
        
        // Integer division always floors the result, so we add 1 if there's a remainder to ceil the value
        int lastPage = reminders.size() / REMINDER_PER_PAGE + (reminders.size() % REMINDER_PER_PAGE == 0 ? 0 : 1);
        
        event.replyComponents(generateContainer(reminders, event.getUser(), 1, lastPage))
            .useComponentsV2().setEphemeral(true).queue(
                hook -> reminderListMessages.put(new GuildUserKey(event.getMember()), new ReminderListMessage(reminders, lastPage))
            );
    }
    
    @Interaction(id = "reminders:page:*")
    public void reminderPage(ButtonInteractionEvent event) {
        ReminderListMessage reminderMessage = getReminderListMessage(event);
        if (reminderMessage == null) return;
        
        String eventId = event.getComponentId();
        int currentPage = eventId.endsWith("first") ? 1
            : eventId.endsWith("prev")  ? reminderMessage.previousPage()
            : eventId.endsWith("next")  ? reminderMessage.nextPage()
            : reminderMessage.lastPage;
        
        event.editComponents(generateContainer(reminderMessage.reminders, event.getUser(), currentPage, reminderMessage.lastPage))
            .useComponentsV2().queue();
    }
    
    @Interaction(id = "reminders:edit:*n")
    public void reminderEdit(MenuActionItemInteractionEvent event) {
        ReminderListMessage reminderMessage = getReminderListMessage(event);
        if (reminderMessage == null) return;
        
        int reminderId = Integer.parseInt(event.getComponentId().substring("reminders:edit:".length(), event.getComponentId().length() - 1));
        String id = event.getCustomId() + ":modal";
        
        ReminderEntity reminder = reminderMessage.reminders.get(reminderId);
        LocalDateTime time = LocalDateTime.ofInstant(reminder.remindAt, ZoneId.of("Europe/Paris"));
        
        TextInput.Builder repeatInput = TextInput.create(id + ":repeat", TextInputStyle.SHORT);
        if (reminder.repeatAfter > 0) repeatInput.setValue(TimeUtils.formatTime(reminder.repeatAfter));
        
        Modal modal = Modal.create(id, "Modifier le rappel")
            .addComponents(
                Label.of(
                    "Modifier le message du rappel",
                    TextInput.create(id + ":input", TextInputStyle.PARAGRAPH)
                        .setPlaceholder("Le message de votre rappel...")
                        .setMinLength(1)
                        .setMaxLength(ScheduledEvents.REMINDER_MAX_MESSAGE_LENGTH - String.valueOf(event.getUser().getIdLong()).length())
                        .setValue(reminder.text)
                        .build()
                ),
                
                Label.of(
                    "Modifier la date du rappel",
                    "La date à laquelle le rappel doit être envoyé. Format: YYYY-MM-DD HH:mm - Fuseau: Europe/Paris.",
                    TextInput.create(id + ":time", TextInputStyle.SHORT)
                        .setPlaceholder("YYYY-MM-DD HH:mm")
                        .setValue(time.getYear() + "-" + String.format("%02d", time.getMonthValue()) + "-" + String.format("%02d", time.getDayOfMonth()) + " " + String.format("%02d", time.getHour()) + ":" + String.format("%02d", time.getMinute()))
                        .build()
                ),
                
                Label.of(
                    "Modifier le temps de répétition du rappel",
                    "Le temps avant de répéter le rappel (A/Y, M, S/w, j/d, H/h, m, s). Si vide, aucune répétition.",
                    repeatInput.setRequired(false).build()
                ),
                
                Label.of(
                    "Envoyé en privé",
                    "Si le rappel doit être envoyé en message privé ou dans le canal.",
                    Checkbox.of(id + ":dm", reminder.dm)
                )
            ).build();

        event.replyModal(modal).queue();
    }
    
    @Interaction(id = "reminders:edit:*n:modal")
    public void reminderEditModal(ModalInteractionEvent event) {
        ReminderListMessage reminderMessage = getReminderListMessage(event);
        if (reminderMessage == null) return;
        
        int reminderId = Integer.parseInt(event.getCustomId().substring("reminders:edit:".length(), event.getCustomId().length() - "n:modal".length()));
        ReminderEntity reminder = reminderMessage.reminders.get(reminderId);
        
        String message = event.getValue(event.getCustomId() + ":input").getAsString();
        String noMentions = MessageDatabase.NO_MENTIONS_PATTERN.matcher(message).replaceAll("");
        String noUrl = MessageDatabase.NO_URL_PATTERN.matcher(noMentions).replaceAll("");
        String newMessage = noUrl.replace("`", "").replace("\\", "");
        
        String timeString = event.getValue(event.getCustomId() + ":time").getAsString();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        LocalDateTime newRemindAt;
        try {
            newRemindAt = LocalDateTime.parse(timeString, formatter);
        }  catch (DateTimeParseException e) {
            newRemindAt = LocalDateTime.ofInstant(reminder.remindAt, ZoneId.of("Europe/Paris"));
        }
        
        long repeatTime = TimeUtils.parseTime(event.getValue(event.getCustomId() + ":repeat").getAsString());
        boolean newRepeat = repeatTime > 0;
        boolean newDm = event.getValue(event.getCustomId() + ":dm").getAsBoolean();
        
        reminder.setText(newMessage).setRemindAt(newRemindAt).setRepeatAfter(newRepeat ? repeatTime : -1).setDm(newDm).setRepeat(newRepeat);
        Database.useExtension(ReminderDao.class, dao -> dao.update(reminder));
        
        if (newDm)
            event.getUser().openPrivateChannel().queue(
                privateChannel -> {
                    if (!privateChannel.canTalk()) {
                        event.getHook().sendMessage("⚠️ Je n'ai pas pu vous envoyer de message privé pour votre rappel. Veuillez vérifier que je peux vous envoyer des messages privés.").setEphemeral(true).queue();
                        return;
                    }
                    
                    DiscordTimestamp timestamp = DiscordTimestamp.from(reminder.remindAt);
                    privateChannel.sendMessage("⏰ Nouveau rappel ajouté pour le " + timestamp.longFull() + " (" + timestamp.relative() + "). Il vous sera envoyé ici.").queue();
                },
                fail -> event.getHook().sendMessage("⚠️ Je n'ai pas pu vous envoyer de message privé pour votre rappel. Veuillez vérifier que je peux vous envoyer des messages privés.").setEphemeral(true).queue()
            );
        
        event.editComponents(generateContainer(reminderMessage.reminders, event.getUser(), reminderMessage.currentPage, reminderMessage.lastPage))
            .useComponentsV2().queue();
    }
    
    @Interaction(id = "reminders:delete:*n")
    public void reminderDelete(MenuActionItemInteractionEvent event) {
        ReminderListMessage reminderMessage = getReminderListMessage(event);
        if (reminderMessage == null) return;
        
        int reminderId = Integer.parseInt(event.getComponentId().substring("reminders:delete:".length(), event.getComponentId().length() - 1));
        Database.useExtension(ReminderDao.class, dao -> dao.delete(reminderMessage.reminders.get(reminderId).id));
        reminderMessage.reminders.remove(reminderId);
        
        event.reply("Le rappel a bien été supprimé.").setEphemeral(true).queue();
        event.getMessage().editMessageComponents(generateContainer(reminderMessage.reminders, event.getUser(), reminderMessage.currentPage, reminderMessage.lastPage))
            .useComponentsV2().queue();
    }
    
    private Container generateContainer(List<ReminderEntity> reminders, User user, int currentPage, int lastPage) {
        List<ContainerChildComponent> components = new ArrayList<>();
        components.add(TextDisplay.of("### Liste des rappels de " + user.getEffectiveName() + " ┃ Page " +  currentPage + "/"+ lastPage));
        
        StringBuilder content = new StringBuilder();
        
        int index = (currentPage - 1) * REMINDER_PER_PAGE;
        for (int i = index; i < index + REMINDER_PER_PAGE; i++) {
            if (i >= reminders.size()) break;
            ReminderEntity reminder = reminders.get(i);
            
            DiscordTimestamp timestamp = DiscordTimestamp.from(reminder.remindAt);
            content.append(timestamp.longFull()).append(" (").append(timestamp.relative()).append(")");
            
            if (reminder.repeat)
                content.append(", ").append(" répété").append(" (tous les ").append(TimeUtils.formatTime(reminder.repeatAfter, true)).append(")");
            if (reminder.dm) content.append(", en messages privés");
            
            content.append("\n>>> ```").append(reminder.text).append("```\n\n");
            components.add(Collapsible.of(
                CollapsibleItem.of(
                    "Rappel n°" + (i + 1),
                    Section.of(
                        OverflowMenu.of(
                            OverflowMenuGroup.of(
                                MenuActionItem.ofDefault("reminders:edit:" + i + "n", "Modifier").withEmoji(Emoji.fromUnicode("✏️")),
                                MenuActionItem.ofDanger("reminders:delete:" + i + "n", "Supprimer").withEmoji(Emoji.fromUnicode("🗑️"))
                            )
                        ),
                        TextDisplay.of(content.toString())
                    )
                ).withExpanded(false)
            ));
            
            content.setLength(0);
        }
        
        components.add(getPagesButton(currentPage, lastPage));
        
        return Container.of(components).withAccentColor(new Color(100, 169, 205));
    }
    
    private ReminderListMessage getReminderListMessage(GenericInteractionCreateEvent event) {
        if (!(event instanceof IReplyCallback replyCallback)) return null;
        
        GuildUserKey key = new GuildUserKey(event.getGuild(), event.getUser());
        ReminderListMessage reminderMessage = reminderListMessages.get(key);
        if (reminderMessage == null || Instant.now().isAfter(reminderMessage.timestamp.plusSeconds(15 * 60))) {
            replyCallback.reply("Cette interaction a expiré. Veuillez réutiliser la commande pour obtenir une nouvelle liste.").setEphemeral(true).queue();
            
            // Remove the button from the message
            if (event instanceof GenericComponentInteractionCreateEvent componentEvent)
                componentEvent.getMessage().editMessageComponents(TextDisplay.of("⚠️ Cette liste de rappels a expirer. Veuillez réutiliser la commande pour obtenir une nouvelle liste."))
                    .useComponentsV2().queue();

            reminderListMessages.remove(key);
            return null;
        }
        return reminderMessage;
    }
    
    private ActionRow getPagesButton(int currentPage, int lastPage) {
        return ActionRow.of(
            Button.secondary("reminders:page:first", "⏪").withDisabled(currentPage == 1),
            Button.secondary("reminders:page:prev", "◀️").withDisabled(currentPage <= 1),
            Button.secondary("reminders:page:next", "▶️").withDisabled(currentPage >= lastPage),
            Button.secondary("reminders:page:last", "⏩").withDisabled(currentPage == lastPage)
        );
    }
}
