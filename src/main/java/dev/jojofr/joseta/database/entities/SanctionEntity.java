package dev.jojofr.joseta.database.entities;

import java.time.Instant;

public record SanctionEntity(
    long guildId,
    int sanctionNumber,
    
    SanctionType type,
    long userId,
    long moderatorId,
    String reason,
    Instant createdAt,
    Instant expiresAt,
    boolean isExpired,
    boolean isPermanent
) {
    public static SanctionEntity create(long guildId, int sanctionNumber, SanctionType type, long userId, long moderatorId, String reason, long durationSeconds) {
        Instant now = Instant.now();
        return new SanctionEntity(guildId, sanctionNumber, type, userId, moderatorId, reason, now, now.plusSeconds(durationSeconds), false, durationSeconds <= 0);
    }
    
    /** The identifier shown to the user, e.g. "B12". */
    public String getSanctionId() { return type.code + String.valueOf(sanctionNumber); }
    
    public enum SanctionType {
        WARN('W'),
        TIMEOUT('T'),
        KICK('K'),
        BAN('B');
        
        public final char code;
        SanctionType(char code) {
            this.code = code;
        }
        
        public static SanctionType fromCode(String code) {
            return switch (code) {
                case "W" -> WARN;
                case "T" -> TIMEOUT;
                case "K" -> KICK;
                case "B" -> BAN;
                default -> throw new IllegalArgumentException("Invalid sanction type code: " + code);
            };
        }
        
        @Override
        public String toString() {
            return switch (this) {
                case WARN -> "Avertissement";
                case TIMEOUT -> "Exclusion";
                case KICK -> "Expulsion";
                case BAN -> "Bannissement";
            };
        }
    }
}
