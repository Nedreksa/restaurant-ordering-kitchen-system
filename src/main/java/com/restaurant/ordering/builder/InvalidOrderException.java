package com.restaurant.ordering.builder;

/** Thrown when a business rule is violated while building an order or handling the cart. */
public class InvalidOrderException extends IllegalArgumentException {

    /** @param message meaningful description of the violation */
    public InvalidOrderException(String message) {
        super(message);
    }
}
