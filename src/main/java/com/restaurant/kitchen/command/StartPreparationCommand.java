package com.restaurant.kitchen.command;

import com.restaurant.kitchen.service.KitchenFacade;

import java.util.Objects;

/** İstasyondaki sıradaki görevi hazırlamaya alır. */
public final class StartPreparationCommand implements KitchenCommand {

    private final KitchenFacade kitchen;
    private final String taskId;

    public StartPreparationCommand(KitchenFacade kitchen, String taskId) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.taskId = taskId;
    }

    @Override
    public String execute() {
        kitchen.startTask(taskId);
        return "Task " + taskId + " started preparing.";
    }

    @Override
    public String description() {
        return "Start task: " + taskId;
    }
}
