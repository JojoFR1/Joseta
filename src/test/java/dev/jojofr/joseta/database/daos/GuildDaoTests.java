package dev.jojofr.joseta.database.daos;

import dev.jojofr.joseta.database.AbstractDaoTest;
import dev.jojofr.joseta.database.entities.GuildEntity;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class GuildDaoTests extends AbstractDaoTest<GuildEntity, GuildDao> {
    
    @Test
    void nextSanctionNumberIncrements() {
        GuildDao dao = getDao();
        upsert(dao, buildDefault());
        
        int sanctionNumber = dao.nextSanctionNumber(1L);
        int nextSanctionNumber = sanctionNumber + 1;
        
        assertThat(dao.nextSanctionNumber(1L)).isEqualTo(nextSanctionNumber);
    }
    
    @Override
    protected Class<GuildDao> getDaoClass() { return GuildDao.class; }
    
    @Override
    protected GuildEntity buildDefault() { return new GuildEntity(1L, "Guild", "url", 999L, 0); }
    @Override
    protected GuildEntity buildFull() { return new GuildEntity(1L, "Full Guild", "full_url", 777L, 0); }
    @Override
    protected GuildEntity buildUpdated() { return new GuildEntity(1L, "Updated Guild", "updated_url", 888L, 43); }
    
    @Override
    protected void upsert(GuildDao dao, GuildEntity entity) { dao.upsert(entity); }
    @Override
    protected GuildEntity fetch(GuildDao dao) { return dao.getById(1L); }
    
    
    @Override
    protected Set<String> excludedDefaultFields() {
        return Set.of("lastSanctionNumber");
    }
}
