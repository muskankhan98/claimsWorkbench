package com.protectyou.claims.service;

import com.protectyou.claims.domain.ClaimStatus;

/** Domain exceptions, translated to RFC 7807 responses by the web layer. */
public final class Exceptions {
    private Exceptions() {}

    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String what, Object id) {
            super(what + " " + id + " not found");
        }
    }

    public static class InvalidTransitionException extends RuntimeException {
        public InvalidTransitionException(ClaimStatus from, ClaimStatus to) {
            super("Cannot move a claim from " + from + " to " + to + ". Allowed: " + from.allowedTargets());
        }
    }

    public static class BusinessRuleException extends RuntimeException {
        public BusinessRuleException(String message) {
            super(message);
        }
    }

    /** Client edited a version of the claim that is no longer current. */
    public static class StaleClaimException extends RuntimeException {
        public StaleClaimException(long expected, long actual) {
            super("This claim was changed by someone else (you had version " + expected
                    + ", current is " + actual + "). Review the latest data and try again.");
        }
    }

    public static class InvalidUploadException extends RuntimeException {
        public InvalidUploadException(String message) {
            super(message);
        }
    }
}
