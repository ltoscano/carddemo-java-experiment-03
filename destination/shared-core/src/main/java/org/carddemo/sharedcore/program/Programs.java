package org.carddemo.sharedcore.program;

import java.util.Locale;
import java.util.Optional;
import java.util.ServiceLoader;

/**
 * How a test, or the batch and online applications, find the implementation of a legacy program by its name:
 * {@link ServiceLoader} over the classpath. A name with no implementation is not an error here; the caller decides.
 * A parity test fails with {@link #notTranslated}: never a skip.
 */
public final class Programs {

    private Programs() {
    }

    public static Optional<BatchProgram> batch(String name) {
        return find(BatchProgram.class, name);
    }

    public static Optional<OnlineProgram> online(String name) {
        return find(OnlineProgram.class, name);
    }

    /** The failure message of a test whose program has no implementation. */
    public static String notTranslated(String name) {
        return name.toUpperCase(Locale.ROOT) + " is not translated yet";
    }

    private static <P> Optional<P> find(Class<P> type, String name) {
        String wanted = name.toUpperCase(Locale.ROOT);
        P found = null;
        for (P p : ServiceLoader.load(type)) {
            String n = type == BatchProgram.class ? ((BatchProgram) p).name() : ((OnlineProgram) p).name();
            if (wanted.equals(n)) {
                if (found != null) {
                    throw new IllegalStateException("two implementations of " + wanted + ": " + found.getClass().getName()
                            + " and " + p.getClass().getName());
                }
                found = p;
            }
        }
        return Optional.ofNullable(found);
    }
}
