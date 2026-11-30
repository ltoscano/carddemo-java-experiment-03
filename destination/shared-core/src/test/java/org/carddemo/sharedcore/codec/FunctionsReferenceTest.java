package org.carddemo.sharedcore.codec;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;

/**
 * FUNCTION TRIM, LENGTH, NUMVAL and NUMVAL-C against the values COBOL computed: {@code functions/output.txt} is the output
 * of {@code functions/FUNCS.cbl} run in the reference image on {@code functions/inputs.txt} (command in
 * {@code functions/README.md}). Each line: the function (columns 1-8), the width w of the argument (10-11), the text
 * (13-52, {@code <LOW-VALUES>} for w bytes X'00'), then after column 53 the result.
 */
class FunctionsReferenceTest {

    private record Line(String function, int width, String argument, String result) {
    }

    private static List<Line> lines() throws IOException {
        try (InputStream in = FunctionsReferenceTest.class.getResourceAsStream("/functions/output.txt")) {
            assertThat(in).as("functions/output.txt").isNotNull();
            List<Line> lines = new ArrayList<>();
            for (String l : new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).split("\n")) {
                if (l.isEmpty()) {
                    continue;
                }
                int w = Integer.parseInt(l.substring(9, 11));
                String text = l.substring(12, 52);
                String argument = text.strip().equals("<LOW-VALUES>") ? Text.lowValues(w) : text.substring(0, w);
                lines.add(new Line(l.substring(0, 8).strip(), w, argument, l.substring(53)));
            }
            return lines;
        }
    }

    @Test
    void every_input_was_run() throws IOException {
        try (InputStream in = FunctionsReferenceTest.class.getResourceAsStream("/functions/inputs.txt")) {
            long inputs = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).lines().filter(l -> !l.isEmpty()).count();
            assertThat(lines()).hasSize((int) inputs);
        }
    }

    @Test
    void trim_and_its_length_as_cobol_computes_them() throws IOException {
        SoftAssertions soft = new SoftAssertions();
        int n = 0;
        for (Line l : lines()) {
            if (!l.function().equals("TRIM")) {
                continue;
            }
            // result: LENGTH(TRIM(arg)) in 4 digits, then [TRIM(arg)]
            int expectedLength = Integer.parseInt(l.result().substring(0, 4));
            String expected = l.result().substring(5, 5 + expectedLength);
            soft.assertThat(Functions.trim(l.argument())).as("TRIM [%s]", l.argument()).isEqualTo(expected);
            soft.assertThat(Functions.length(Functions.trim(l.argument()))).as("LENGTH(TRIM [%s])", l.argument()).isEqualTo(expectedLength);
            n++;
        }
        soft.assertAll();
        assertThat(n).isGreaterThanOrEqualTo(10);
    }

    @Test
    void length_of_a_field_as_cobol_computes_it() throws IOException {
        int n = 0;
        for (Line l : lines()) {
            // LENGTHV (a variable reference modification) is left out: GnuCOBOL 3.2 answers the length of the whole
            // field there, and no program applies LENGTH to one (functions/README.md)
            if (l.function().equals("LENGTH")) {
                assertThat(Functions.length(l.argument())).as("LENGTH of %d characters", l.width())
                        .isEqualTo(Integer.parseInt(l.result().strip()));
                n++;
            }
        }
        assertThat(n).isEqualTo(4);
    }

    @Test
    void numval_and_numval_c_as_cobol_computes_them() throws IOException {
        SoftAssertions soft = new SoftAssertions();
        int n = 0;
        for (Line l : lines()) {
            boolean numval = l.function().equals("NUMVAL");
            if (!numval && !l.function().equals("NUMVAL-C")) {
                continue;
            }
            BigDecimal expected = new BigDecimal(l.result().strip());
            BigDecimal actual = numval ? Functions.numval(l.argument()) : Functions.numvalC(l.argument());
            soft.assertThat(actual).as("%s [%s]", l.function(), l.argument()).isEqualByComparingTo(expected);
            n++;
        }
        soft.assertAll();
        assertThat(n).isGreaterThanOrEqualTo(60);
    }

    @Test
    void numval_keeps_the_decimals_it_read_as_scale() {
        // the value of "12.34" is 12.34 with scale 2; a COMPUTE stores it with the picture of the receiving field
        assertThat(Functions.numval("12.34").scale()).isEqualTo(2);
        assertThat(Functions.numval("0000000050.00").scale()).isEqualTo(2);   // the form COPAUA0C:377 passes
        assertThat(Functions.numval("0000000050.00")).isEqualTo(new BigDecimal("50.00"));
        assertThat(Functions.numvalC("$1,234.5").scale()).isEqualTo(1);
        assertThat(Functions.numval("  ").scale()).isZero();
    }
}
