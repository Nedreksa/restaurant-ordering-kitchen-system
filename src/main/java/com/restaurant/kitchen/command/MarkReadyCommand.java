package com.restaurant.kitchen.command;

import com.restaurant.kitchen.service.KitchenFacade;

import java.util.Objects;

/** Hazırlığı biten (kalan süre 0) görevi hazır işaretler. */
public final class MarkReadyCommand implements KitchenCommand {

    private final KitchenFacade kitchen;
    private final String taskId;

    public MarkReadyCommand(KitchenFacade kitchen, String taskId) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.taskId = taskId;
    }

    @Override
    public String execute() {
        kitchen.completeTask(taskId);
        return "Görev " + taskId + " hazır.";
    }

    @Override
    public String description() {
        return "Görevi hazır işaretle: " + taskId;
    }
}
