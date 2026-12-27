package dev.jojofr.joseta.database.helper;

import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.UserDao;
import dev.jojofr.joseta.database.entities.UserEntity;
import net.dv8tion.jda.api.entities.Member;

public class UserDatabase {
    
    public static void addTimeVoice(Member member, long timeSpent) { increment(member, UserDao.Counter.TIME_VOICE, timeSpent); }
    public static void incrementCountingSuccess(Member member, boolean special) { increment(member, special ? UserDao.Counter.COUNTING_SPECIAL_SUCCESS : UserDao.Counter.COUNTING_SUCCESS, 1); }
    public static void incrementCountingFail(Member member, boolean special) { increment(member, special ? UserDao.Counter.COUNTING_SPECIAL_FAIL : UserDao.Counter.COUNTING_FAIL, 1); }
    
    private static void increment(Member member, UserDao.Counter counter, long amount) {
        UserEntity user = UserEntity.create(member);
        Database.runAsync("increment " + counter, () -> Database.users().increment(user, counter, amount));
    }
}
