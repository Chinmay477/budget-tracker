package dev.budget.api.transaction.enums;

/**
 * Why the transaction could not be parsed.
 */
public enum UnparsedReason {
    NO_TEMPLATE,       // parser could not read it
    UNKNOWN_ACCOUNT,   // no account or card with those digits
    SAVE_FAILED        // used later, in the Gmail step
}
