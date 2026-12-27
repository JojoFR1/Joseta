package dev.jojofr.joseta.database.daos;

import dev.jojofr.joseta.database.AbstractDaoTest;
import dev.jojofr.joseta.database.entities.MessageEntity;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Testcontainers
class MessageDaoTests extends AbstractDaoTest<MessageEntity, MessageDao> {
    
    @Override
    protected Class<MessageDao> getDaoClass() { return MessageDao.class; }
    
    @Override
    protected MessageEntity buildDefault() { return new MessageEntity(11111L, 1L, 2L, 3L, "Hello World", "Hello World", Instant.now()); }
    @Override
    protected MessageEntity buildFull() { return new MessageEntity(11111L, 2L, 3L, 4L, "Full Content", "Full Markov Content", Instant.now().minusSeconds(3600).truncatedTo(ChronoUnit.MICROS)); }
    @Override
    protected MessageEntity buildUpdated() { return new MessageEntity(11111L, 1L, 5L, 6L, "Updated Content", "Updated Markov Content", Instant.now().minusSeconds(1800).truncatedTo(ChronoUnit.MICROS)); }
    
    @Override
    protected void upsert(MessageDao dao, MessageEntity entity) { dao.upsert(entity); }
    @Override
    protected MessageEntity fetch(MessageDao dao) { return dao.getById(11111L); }
}
