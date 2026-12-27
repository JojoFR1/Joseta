package dev.jojofr.joseta.database.entities;

import net.dv8tion.jda.api.entities.Guild;

public record GuildEntity(
    long id,
    
    String name,
    String iconUrl,
    long ownerId,
    
    int lastSanctionNumber
) {
    public static GuildEntity create(Guild guild) {
        return new GuildEntity(guild.getIdLong(), guild.getName(), guild.getIconUrl(), guild.getOwnerIdLong(), 0);
    }
}
