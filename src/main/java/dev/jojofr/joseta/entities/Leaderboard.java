package dev.jojofr.joseta.entities;

import dev.jojofr.joseta.database.entities.LeaderboardEntry;

import java.util.ArrayList;
import java.util.List;

public class Leaderboard {
    private static final int LOAD_SIZE = 50;
    
    private final Loader loader;
    private final List<LeaderboardEntry> entries = new ArrayList<>();
    private boolean complete = false;
    
    public Leaderboard(Loader loader) { this.loader = loader; }
    
    public synchronized List<LeaderboardEntry> get(int start, int end) {
        while (entries.size() < end && !complete) {
            List<LeaderboardEntry> loaded = loader.load(LOAD_SIZE, entries.size());
            entries.addAll(loaded);
            complete = loaded.size() < LOAD_SIZE;
        }
        
        if (start >= entries.size()) return List.of();
        return List.copyOf(entries.subList(start, Math.min(end, entries.size())));
    }
    
    @FunctionalInterface
    public interface Loader {
        List<LeaderboardEntry> load(int limit, int offset);
    }
}
