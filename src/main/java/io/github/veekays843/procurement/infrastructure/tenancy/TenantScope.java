package io.github.veekays843.procurement.infrastructure.tenancy;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Which organisation's rows the current thread may see. Set per request from the access
 * token, applied to every database connection by {@link TenantAwareDataSource}.
 * No scope at all means no tenant rows are visible.
 */
public final class TenantScope {

    /** {@code bypass} is only for the sign-in lookup, before the organisation is known. */
    public record Scope(UUID tenantId, boolean bypass) {
    }

    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    private TenantScope() {
    }

    public static Scope current() {
        return CURRENT.get();
    }

    public static void set(UUID tenantId) {
        CURRENT.set(new Scope(tenantId, false));
    }

    public static void clear() {
        CURRENT.remove();
    }

    /** Runs {@code work} with row-level security bypassed, then restores the previous scope. */
    public static <T> T bypassing(Supplier<T> work) {
        Scope previous = CURRENT.get();
        CURRENT.set(new Scope(null, true));
        try {
            return work.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }
}
