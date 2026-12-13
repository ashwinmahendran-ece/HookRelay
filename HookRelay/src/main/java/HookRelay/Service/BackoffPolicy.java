package HookRelay.Service;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BackoffPolicy {

    private final long baseDelayMs;
    private final long maxDelayMs;

    public BackoffPolicy(
            @Value("${hookrelay.retry.base-delay-ms:5000}") long baseDelayMs,
            @Value("${hookrelay.retry.max-delay-ms:300000}") long maxDelayMs
    ) {
        this.baseDelayMs = Math.max(100L, baseDelayMs);
        this.maxDelayMs = Math.max(this.baseDelayMs, maxDelayMs);
    }

    public Instant nextRetryAt(int attemptNumber, Instant now) {
        int exponent = Math.max(0, Math.min(attemptNumber - 1, 20));
        long multiplier = 1L << exponent;

        long uncappedDelay;
        try {
            uncappedDelay = Math.multiplyExact(baseDelayMs, multiplier);
        } catch (ArithmeticException ex) {
            uncappedDelay = maxDelayMs;
        }

        long cappedDelay = Math.min(uncappedDelay, maxDelayMs);
        long jitteredDelayMs = ThreadLocalRandom.current().nextLong(0L, cappedDelay + 1L);

        return now.plusMillis(jitteredDelayMs);
    }
}