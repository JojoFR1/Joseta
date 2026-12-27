package dev.jojofr.joseta.database.helper;

import dev.jojofr.joseta.database.Database;
import dev.jojofr.joseta.database.daos.UserDao;
import dev.jojofr.joseta.database.entities.UserEntity;
import net.dv8tion.jda.api.entities.Member;

public class UserDatabase {
    
    public static void addTimeVoice(Member member, long timeSpent) {
        Database.runAsync("add voice time", () -> Database.users().addTimeVoice((new UserEntity(member).setTimeVoice(timeSpent))));
    }
    public static void incrementCountingSuccess(Member member) {
        Database.runAsync("count a success", () -> Database.users().incrementCountingSuccess(new UserEntity(member)));
    }
    public static void incrementCountingFail(Member member) {
        Database.runAsync("count a fail", () -> Database.users().incrementCountingFail(new UserEntity(member)));
    }
    public static void incrementCountingSpecialSuccess(Member member) {
        Database.runAsync("count a special success", () -> Database.users().incrementCountingSpecialSuccess(new UserEntity(member)));
    }
    public static void incrementCountingSpecialFail(Member member) {
        Database.runAsync("count a special fail", () -> Database.users().incrementCountingSpecialFail(new UserEntity(member)));
    }
}
