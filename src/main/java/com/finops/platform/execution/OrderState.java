package com.finops.platform.execution;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum OrderState {
    NEW,
    PENDING_NEW,
    OPEN,
    PARTIALLY_FILLED,
    FILLED,
    CANCELLED,
    REJECTED;

    private static final Map<OrderState, Set<OrderState>> TRANSITIONS = Map.of(
            NEW, EnumSet.of(PENDING_NEW, REJECTED),
            PENDING_NEW, EnumSet.of(OPEN, REJECTED, CANCELLED),
            OPEN, EnumSet.of(PARTIALLY_FILLED, FILLED, CANCELLED, REJECTED),
            PARTIALLY_FILLED, EnumSet.of(PARTIALLY_FILLED, FILLED, CANCELLED),
            FILLED, EnumSet.noneOf(OrderState.class),
            CANCELLED, EnumSet.noneOf(OrderState.class),
            REJECTED, EnumSet.noneOf(OrderState.class)
    );

    public boolean canTransitionTo(OrderState next) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(next);
    }
}
