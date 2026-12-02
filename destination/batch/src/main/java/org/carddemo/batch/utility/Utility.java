package org.carddemo.batch.utility;

import java.util.Locale;
import java.util.Optional;

/**
 * A system utility a job step executes ({@code EXEC PGM=IDCAMS}, {@code SORT}, {@code IEFBR14}): only the
 * statements the jobs of the legacy write are understood; any other is refused with return code 12 (IDCAMS) or 16
 * (SORT), with a line in the job log saying what was not understood. IEBGENER and the SUM statement of SORT are
 * named by the issue but used by none of the jobs of this unit (they are in {@code DUSRSECJ.jcl},
 * {@code DEFGDGD.jcl}, {@code ESDSRRDS.jcl}, {@code INTRDRJ1.JCL} and {@code TRANEXTR.jcl}, jobs of other units):
 * not written here (decision JR9).
 */
public interface Utility {

    /** Runs the step; returns its return code. */
    int run(UtilityStep step);

    /** The utility of a program name, if it is one. */
    static Optional<Utility> of(String program) {
        return switch (program.toUpperCase(Locale.ROOT)) {
            case "IEFBR14" -> Optional.of(step -> 0);
            case "IDCAMS" -> Optional.of(new Idcams());
            case "SORT" -> Optional.of(new Sort());
            default -> Optional.empty();
        };
    }
}
