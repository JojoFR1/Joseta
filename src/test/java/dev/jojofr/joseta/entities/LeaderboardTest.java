package dev.jojofr.joseta.entities;

import dev.jojofr.joseta.database.entities.LeaderboardEntry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LeaderboardTest {
    private final AtomicInteger loads = new AtomicInteger();
    
    // A leaderboard of entries with the ids 0, 1, 2... that counts its queries.
    private Leaderboard leaderboardOf(int size) {
        return new Leaderboard((limit, offset) -> {
            loads.incrementAndGet();
            return LongStream.range(offset, Math.min(size, offset + limit)).mapToObj(id -> new LeaderboardEntry(id, 1)).toList();
        });
    }
    
    private static List<Long> ids(List<LeaderboardEntry> entries) { return entries.stream().map(LeaderboardEntry::id).toList(); }
    
    @Test
    void loadsOnlyWhatThePagesNeed() {
        Leaderboard leaderboard = leaderboardOf(120);
        
        assertEquals(List.of(10L, 11L, 12L), ids(leaderboard.get(10, 13)));
        assertEquals(1, loads.get());
        assertEquals(List.of(49L, 50L), ids(leaderboard.get(49, 51)));
        assertEquals(2, loads.get());
    }
    
    @Test
    void theLastPageCanBeShorterAndIsNotLoadedAgain() {
        Leaderboard leaderboard = leaderboardOf(12);
        
        assertEquals(List.of(10L, 11L), ids(leaderboard.get(10, 20)));
        assertEquals(List.of(10L, 11L), ids(leaderboard.get(10, 20)));
        assertEquals(List.of(), leaderboard.get(20, 30));
        assertEquals(1, loads.get());
    }
}
