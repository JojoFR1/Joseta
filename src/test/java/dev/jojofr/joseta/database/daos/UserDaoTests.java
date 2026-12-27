package dev.jojofr.joseta.database.daos;

import dev.jojofr.joseta.database.AbstractDaoTest;
import dev.jojofr.joseta.database.entities.UserEntity;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class UserDaoTests extends AbstractDaoTest<UserEntity, UserDao> {
    
    @Override
    protected Class<UserDao> getDaoClass() { return UserDao.class; }
    
    @Override
    protected UserEntity buildDefault() { return new UserEntity(99L, 1L, "User", "url", Instant.now(), 0, 0, 0, 0, 0, 0); }
    @Override
    protected UserEntity buildFull() { return new UserEntity(99L, 1L, "Full User", "full_url", Instant.now().minusSeconds(3600).truncatedTo(ChronoUnit.MICROS), 10, 120, 5, 2, 3, 1); }
    @Override
    protected UserEntity buildUpdated() { return new UserEntity(99L, 1L, "Updated User", "updated_url", Instant.now().minusSeconds(1800).truncatedTo(ChronoUnit.MICROS), 20, 240, 10, 4, 6, 2); }
    
    @ParameterizedTest
    @EnumSource(UserDao.Counter.class)
    void incrementCreatesTheUserThenAdds(UserDao.Counter counter) {
        UserDao dao = getDao();
        UserEntity user = new UserEntity(1000L + counter.ordinal(), 1L, "Counter", null, Instant.now(), 0, 0, 0, 0, 0, 0);
        
        dao.increment(user, counter, 5);
        dao.increment(user, counter, 2);
        
        UserEntity fetched = dao.getById(user.id(), 1L);
        long value = switch (counter) {
            case SANCTION_COUNT -> fetched.sanctionCount();
            case TIME_VOICE -> fetched.timeVoice();
            case COUNTING_SUCCESS -> fetched.countingSuccess();
            case COUNTING_FAIL -> fetched.countingFail();
            case COUNTING_SPECIAL_SUCCESS -> fetched.countingSpecialSuccess();
            case COUNTING_SPECIAL_FAIL -> fetched.countingSpecialFail();
        };
        assertThat(value).isEqualTo(7);
    }
    
    @Override
    protected void upsert(UserDao dao, UserEntity entity) { dao.upsert(entity); }
    @Override
    protected UserEntity fetch(UserDao dao) { return dao.getById(99L, 1L); }
    
    @Override
    protected Set<String> excludedFields() { return Set.of("id", "guildId"); }
}
