package com.finops.platform.reconciliation;

public enum MatchLayer {
    EXACT,
    TOLERANCE,
    ONE_TO_MANY,
    MANY_TO_ONE,
    SCORED
}
