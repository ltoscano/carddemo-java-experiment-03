package org.carddemo.accounts.online;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The tables of {@link CsLkpCdy} against the copybook they were taken from, {@code legacy/app/cpy/CSLKPCDY.cpy}, read
 * under $LEGACY_DIR (mounted read-only by the test service of compose.yaml; a missing copybook fails, it is not
 * skipped): each 88 level, every quoted value from its VALUES to the period that ends the clause.
 */
class CsLkpCdyTest {

    private static Map<String, List<String>> conditionNames() throws IOException {
        String dir = System.getenv("LEGACY_DIR");
        assertThat(dir).as("LEGACY_DIR (set by the test service of compose.yaml)").isNotBlank();
        List<String> lines = Files.readAllLines(Path.of(dir, "app", "cpy", "CSLKPCDY.cpy"), StandardCharsets.ISO_8859_1);
        Map<String, List<String>> out = new LinkedHashMap<>();
        Pattern name = Pattern.compile("88 (\\S+) VALUES");
        Pattern value = Pattern.compile("'([^']*)'");
        Pattern end = Pattern.compile("'\\s*\\.\\s*$");
        List<String> current = null;
        for (String line : lines) {
            Matcher m = name.matcher(line);
            if (m.find()) {
                current = new ArrayList<>();
                out.put(m.group(1), current);
            }
            if (current != null) {
                Matcher v = value.matcher(line);
                while (v.find()) {
                    current.add(v.group(1));
                }
                if (end.matcher(line).find()) {
                    current = null;
                }
            }
        }
        return out;
    }

    @Test
    void the_three_tables_hold_exactly_the_values_of_the_copybook() throws IOException {
        Map<String, List<String>> copybook = conditionNames();
        assertThat(copybook.get("VALID-GENERAL-PURP-CODE")).hasSize(410);
        assertThat(copybook.get("VALID-US-STATE-CODE")).hasSize(56);
        assertThat(copybook.get("VALID-US-STATE-ZIP-CD2-COMBO")).hasSize(240);
        assertThat(CsLkpCdy.VALID_GENERAL_PURP_CODE).isEqualTo(Set.copyOf(copybook.get("VALID-GENERAL-PURP-CODE")));
        assertThat(CsLkpCdy.VALID_US_STATE_CODE).isEqualTo(Set.copyOf(copybook.get("VALID-US-STATE-CODE")));
        assertThat(CsLkpCdy.VALID_US_STATE_ZIP_CD2_COMBO).isEqualTo(Set.copyOf(copybook.get("VALID-US-STATE-ZIP-CD2-COMBO")));
    }

    /** Values a reader can check by eye in the copybook: CSLKPCDY.cpy:521 (201), :1014 (AL), :1074 (AA34), :1313 (WY83). */
    @Test
    void values_read_by_hand_from_the_copybook() {
        assertThat(CsLkpCdy.validGeneralPurpCode("201")).isTrue();
        assertThat(CsLkpCdy.validGeneralPurpCode("200")).isFalse();     // VALID-EASY-RECOG-AREA-CODE only, :931
        assertThat(CsLkpCdy.validUsStateCode("AL")).isTrue();
        assertThat(CsLkpCdy.validUsStateCode("al")).isFalse();
        assertThat(CsLkpCdy.validUsStateZipCd2Combo("AA34")).isTrue();
        assertThat(CsLkpCdy.validUsStateZipCd2Combo("WY83")).isTrue();
        assertThat(CsLkpCdy.validUsStateZipCd2Combo("NY94")).isFalse();
    }
}
