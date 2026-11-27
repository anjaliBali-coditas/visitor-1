package com.coditas.visitor.interview;

/**
 * Interview lifecycle.
 * <pre>
 * SCHEDULED --check-in--> CHECKED_IN --check-out--> COMPLETED
 *     |                       | (allotted time passes)
 *     |                       v
 *     |                    OVERDUE --check-out--> COMPLETED (flagged as exceeded)
 *     +--> CANCELLED / NO_SHOW
 * </pre>
 */
public enum InterviewStatus {
    SCHEDULED,
    CHECKED_IN,
    OVERDUE,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    /** Candidate is currently inside the office. */
    public boolean isInside() {
        return this == CHECKED_IN || this == OVERDUE;
    }
}
