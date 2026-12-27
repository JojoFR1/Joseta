package dev.jojofr.joseta.annotations;

import dev.jojofr.joseta.commands.*;
import dev.jojofr.joseta.events.MessageEvents;
import dev.jojofr.joseta.events.MiscEvents;
import dev.jojofr.joseta.events.SanctionEvents;
import dev.jojofr.joseta.events.SetupEvents;

import java.util.List;

public final class Modules {
    private  Modules() {}
    
    public static List<Object> interactions() {
        return List.of(
            new ConfigurationCommand(),
            new MiscCommands(),
            new ModerationCommands(),
            new ReminderCommand(),
            new StatsCommand()
        );
    }
    
    public static List<Object> events() {
        return List.of(
            new MessageEvents(),
            new MiscEvents(),
            new SanctionEvents(),
            new SetupEvents()
        );
    }
}
