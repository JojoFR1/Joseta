package dev.jojofr.joseta.database.daos;

import dev.jojofr.joseta.database.entities.LeaderboardEntry;
import dev.jojofr.joseta.database.entities.UserEntity;
import org.jdbi.v3.sqlobject.config.RegisterConstructorMapper;
import org.jdbi.v3.sqlobject.config.RegisterFieldMapper;
import org.jdbi.v3.sqlobject.customizer.BindFields;
import org.jdbi.v3.sqlobject.customizer.BindMethods;
import org.jdbi.v3.sqlobject.customizer.Define;
import org.jdbi.v3.sqlobject.statement.SqlQuery;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;

import java.util.List;

public interface UserDao {
    @SqlUpdate("""
        INSERT INTO users (id, guild_id, name, avatar_url, creation_date, sanction_count, time_voice, counting_success, counting_fail, counting_special_success, counting_special_fail)
        VALUES (:id, :guildId, :name, :avatarUrl, :creationDate, :sanctionCount, :timeVoice, :countingSuccess, :countingFail, :countingSpecialSuccess, :countingSpecialFail)
        ON CONFLICT (id, guild_id) DO UPDATE SET
            name = EXCLUDED.name,
            avatar_url = EXCLUDED.avatar_url,
            creation_date = EXCLUDED.creation_date,
            sanction_count = EXCLUDED.sanction_count,
            time_voice = EXCLUDED.time_voice,
            counting_success = EXCLUDED.counting_success,
            counting_fail = EXCLUDED.counting_fail,
            counting_special_success = EXCLUDED.counting_special_success,
            counting_special_fail = EXCLUDED.counting_special_fail
    """)
    void upsert(@BindMethods UserEntity user);
    
    @SqlUpdate("""
        INSERT INTO users (id, guild_id, name, avatar_url, creation_date, <counter>)
            VALUES (:id, :guildId, :name, :avatarUrl, :creationDate, :amount)
        ON CONFLICT (id, guild_id) DO UPDATE SET
            <counter> = users.<counter> + EXCLUDED.<counter>,
            name = EXCLUDED.name,
            avatar_url = EXCLUDED.avatar_url,
            creation_date = EXCLUDED.creation_date
    """)
    void increment(@BindMethods UserEntity user, @Define Counter counter, long amount);
    
    enum Counter { SANCTION_COUNT, TIME_VOICE, COUNTING_SUCCESS, COUNTING_FAIL, COUNTING_SPECIAL_SUCCESS, COUNTING_SPECIAL_FAIL }
    
    
    @SqlQuery("SELECT id, time_voice as count FROM users WHERE guild_id = :guildId AND time_voice > 0 ORDER BY time_voice DESC LIMIT :limit OFFSET :offset")
    List<LeaderboardEntry> getVoiceLeaderboard(long guildId, int limit, int offset);
    
    @SqlQuery("SELECT id, counting_success as count FROM users WHERE guild_id = :guildId AND counting_success > 0 ORDER BY counting_success DESC LIMIT :limit OFFSET :offset")
    List<LeaderboardEntry> getCountingLeaderboard(long guildId, int limit, int offset);
    
    @SqlQuery("SELECT id, counting_special_success as count FROM users WHERE guild_id = :guildId AND counting_special_success > 0 ORDER BY counting_special_success DESC LIMIT :limit OFFSET :offset")
    List<LeaderboardEntry> getCountingSpecialLeaderboard(long guildId, int limit, int offset);
    
    @SqlQuery("SELECT * FROM users WHERE id = :id AND guild_id = :guildId")
    UserEntity getById(long id, long guildId);
    
    @SqlQuery("SELECT COALESCE(SUM(time_voice), 0) FROM users WHERE guild_id = :guildId")
    long getTotalTimeVoice(long guildId);
    
    @SqlQuery("SELECT COUNT(*) FROM users WHERE guild_id = :guildId AND time_voice > 0")
    int getMemberCountWithVoiceInGuild(long guildId);
    
    @SqlQuery("SELECT COUNT(*) FROM users WHERE guild_id = :guildId AND counting_success > 0")
    int getMemberCountWithCountingSuccessInGuild(long guildId);
    
    @SqlQuery("SELECT COUNT(*) FROM users WHERE guild_id = :guildId AND counting_special_success > 0")
    int getMemberCountWithCountingSpecialSuccessInGuild(long guildId);
    
    
    @SqlUpdate("DELETE FROM users WHERE id = :id AND guild_id = :guildId")
    void delete(long id, long guildId);
}
