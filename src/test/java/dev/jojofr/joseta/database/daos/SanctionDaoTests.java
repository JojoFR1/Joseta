package dev.jojofr.joseta.database.daos;

import dev.jojofr.joseta.database.AbstractDaoTest;
import dev.jojofr.joseta.database.entities.SanctionEntity;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class SanctionDaoTests extends AbstractDaoTest<SanctionEntity, SanctionDao> {
    
    @Override
    protected Class<SanctionDao> getDaoClass() { return SanctionDao.class; }
    
    @Override
    protected SanctionEntity buildDefault() { return SanctionEntity.create(1L, 1, SanctionEntity.SanctionType.TIMEOUT, 2L, 3L, "Reason", 3600L); }
    @Override
    protected SanctionEntity buildFull() {
        Instant createdAt = Instant.now().minusSeconds(500).truncatedTo(ChronoUnit.MICROS);
        return new SanctionEntity(1L, 1, SanctionEntity.SanctionType.BAN, 2L, 3L, "Full Reason", createdAt, createdAt.plusSeconds(1000), true, true);
    }
    @Override
    protected SanctionEntity buildUpdated() {
        Instant createdAt = Instant.now().minusSeconds(250).truncatedTo(ChronoUnit.MICROS);
        return new SanctionEntity(1L, 1, SanctionEntity.SanctionType.KICK, 2L, 3L, "Updated Reason", createdAt, createdAt.plusSeconds(500), false, false);
    }
    
    @Test
    void setExpiredOnlyChangesTheExpiration() {
        SanctionDao dao = getDao();
        SanctionEntity sanction = buildUpdated();
        dao.upsert(sanction);
        
        dao.setExpired(sanction.guildId(), sanction.sanctionNumber());
        
        SanctionEntity fetched = fetch(dao);
        assertThat(fetched.isExpired()).isTrue();
        assertThat(fetched.reason()).isEqualTo(sanction.reason());
        assertThat(fetched.expiresAt()).isEqualTo(sanction.expiresAt());
    }
    
    @Override
    protected void upsert(SanctionDao dao, SanctionEntity entity) { dao.upsert(entity); }
    @Override
    protected SanctionEntity fetch(SanctionDao dao) { return dao.getByUserId(1L, 2L, 0, 1).getFirst(); }
    
    @Override
    protected Set<String> excludedFields() {
        return Set.of("guildId", "sanctionNumber", "userId", "moderatorId");
    }
}
