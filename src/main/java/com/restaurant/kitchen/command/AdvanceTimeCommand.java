package com.restaurant.kitchen.command;

import com.restaurant.kitchen.service.KitchenFacade;

import java.util.Objects;

/** Mantıksal zamanı ilerletir; zaman yalnızca bu komutla ilerler. */
public final class AdvanceTimeCommand implements KitchenCommand {

    private final KitchenFacade kitchen;
    private final int minutes;

    public AdvanceTimeCommand(KitchenFacade kitchen, int minutes) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.minutes = minutes;
    }

    @Override
    public String execute() {
        kitchen.advanceMinutes(minutes);
        return "Time advanced " + minutes + " min; kitchen clock: minute " + kitchen.simulatedMinute() + ".";
    }

    @Override
    public String description() {
        return "Advance time: " + minutes + " min";
    }
}
