package HookRelay.HookRelay.Enum;

public enum AttemptOutcome {
    SUCCESS,
    FAILED_RETRYABLE,
    FAILED_NON_RETRYABLE,
    TIMEOUT,
    NETWORK_ERROR
}