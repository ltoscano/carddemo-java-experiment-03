package org.carddemo.batch.utility;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.carddemo.batch.dataset.Allocation;
import org.carddemo.batch.utility.Records.UtilityException;
import org.carddemo.sharedcore.codec.CodePage;

/**
 * TSO in batch ({@code EXEC PGM=IKJEFT1B}) with the one command the jobs of this unit give it in SYSTSIN:
 * {@code %TXT2PDF ... IN DD:dd OUT 'dataset'} ({@code legacy/app/jcl/TXT2PDF1.JCL:37-39}), which converts the text
 * records of a DD into a PDF dataset. A line ending in {@code +} goes on in the next line, whose leading blanks are
 * dropped (TSO continuation). Any other command, or keyword of TXT2PDF, is not understood: return code 12 with a line
 * in the job log; the return code of the step is the highest of its commands.
 *
 * <p>The converter of the legacy (the exec TXT2PDF, {@code TXT2PDF1.JCL:28-31}) is not in the tree: the PDF is
 * written with Apache PDFBox (decision S15). Its text is the text of the records, code page 037, one line per record;
 * its layout is this class's (decision EE5), and <b>layout parity with the legacy PDF is unresolved</b> (S15): Letter
 * pages, portrait, Courier 9 points, 60 lines a page, blank records as empty lines. {@code BROWSE Y} asks TXT2PDF to
 * open the PDF in an ISPF browse once written; in batch there is no ISPF: it is accepted and has no effect.
 */
final class Tso implements Utility {

    static final int NOT_UNDERSTOOD = 12;

    static final int LINES_PER_PAGE = 60;
    static final int FONT_SIZE = 9;
    static final int LEADING = 11;
    static final int MARGIN = 36;
    /** The height of a Letter page, in points (11 inches). */
    static final int LETTER_HEIGHT = 792;

    private static final Pattern DD = Pattern.compile("(?i)DD:([A-Z0-9#@$]{1,8})");
    private static final Pattern QUOTED = Pattern.compile("'([^']+)'");

    @Override
    public int run(UtilityStep step) {
        int highest = 0;
        for (String command : commands(step.cards("SYSTSIN"))) {
            step.log().line("READY");
            step.log().line(command);
            int rc;
            try {
                rc = command(step, command);
            } catch (UtilityException e) {
                step.log().line("ERROR: " + e.getMessage());
                rc = NOT_UNDERSTOOD;
            }
            step.log().line("RETURN CODE " + rc);
            highest = Math.max(highest, rc);
        }
        step.log().line("READY");
        step.log().line("END");
        return highest;
    }

    /** The commands of SYSTSIN, continuations joined. */
    static List<String> commands(List<String> cards) {
        List<String> commands = new ArrayList<>();
        StringBuilder current = null;
        for (String card : cards) {
            String text = current == null ? card.strip() : card.stripLeading();
            String line = text.stripTrailing();
            boolean goesOn = line.endsWith("+");
            if (goesOn) {
                line = line.substring(0, line.length() - 1);
            }
            current = current == null ? new StringBuilder(line) : current.append(line);
            if (!goesOn) {
                if (!current.toString().isBlank()) {
                    commands.add(current.toString().strip());
                }
                current = null;
            }
        }
        if (current != null && !current.toString().isBlank()) {
            commands.add(current.toString().strip());
        }
        return commands;
    }

    private int command(UtilityStep step, String command) {
        String[] words = command.split("\\s+", 2);
        if (!words[0].equalsIgnoreCase("%TXT2PDF")) {
            throw new UtilityException("command not understood: " + words[0]);
        }
        Map<String, String> keywords = keywords(words.length > 1 ? words[1] : "");
        for (String k : keywords.keySet()) {
            if (!List.of("IN", "OUT", "BROWSE").contains(k)) {
                throw new UtilityException("keyword of TXT2PDF not understood: " + k);
            }
        }
        Matcher in = DD.matcher(keywords.getOrDefault("IN", ""));
        Matcher out = QUOTED.matcher(keywords.getOrDefault("OUT", ""));
        if (!in.matches() || !out.matches()) {
            throw new UtilityException("TXT2PDF needs IN DD:name and OUT 'dataset'");
        }
        Allocation dd = step.dd(in.group(1).toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new UtilityException("DD " + in.group(1) + " not allocated"));
        List<String> lines = new ArrayList<>();
        for (Allocation.Bound part : dd.parts()) {
            for (byte[] r : Records.read(part, step.catalog())) {
                lines.add(CodePage.CP037.decode(r));
            }
        }
        Path pdf = step.catalog().file(out.group(1));
        write(lines, pdf);
        step.log().line("TXT2PDF: " + lines.size() + " LINES OF DD " + dd.dd().name() + " WRITTEN TO " + out.group(1)
                + " (" + pages(lines.size()) + " PAGES)");
        return 0;
    }

    /** {@code KEY value KEY value ...}, a quoted value kept whole; a keyword without value maps to "". */
    static Map<String, String> keywords(String text) {
        Map<String, String> keywords = new LinkedHashMap<>();
        Matcher m = Pattern.compile("'[^']*'|\\S+").matcher(text);
        List<String> tokens = new ArrayList<>();
        while (m.find()) {
            tokens.add(m.group());
        }
        for (int i = 0; i < tokens.size(); i += 2) {
            keywords.put(tokens.get(i).toUpperCase(Locale.ROOT), i + 1 < tokens.size() ? tokens.get(i + 1) : "");
        }
        return keywords;
    }

    static int pages(int lines) {
        return Math.max(1, (lines + LINES_PER_PAGE - 1) / LINES_PER_PAGE);
    }

    /**
     * The PDF of the lines, written to {@code file} (replacing it). The text of each page is written as PDF operators
     * with whole-number operands ({@code Tf}, {@code TL}, {@code Td}, {@code Tj}, {@code T*}): the drawing methods of
     * PDFBox take {@code float}, which no production class may use (rule floating-point-amounts).
     */
    static void write(List<String> lines, Path file) {
        PDType1Font font = new PDType1Font(Standard14Fonts.FontName.COURIER);
        try (PDDocument document = new PDDocument()) {
            for (int p = 0; p < pages(lines.size()); p++) {
                PDPage page = new PDPage(PDRectangle.LETTER);
                PDResources resources = new PDResources();
                COSName f = resources.add(font);
                page.setResources(resources);
                StringBuilder content = new StringBuilder();
                content.append("BT\n/").append(f.getName()).append(' ').append(FONT_SIZE).append(" Tf\n")
                        .append(LEADING).append(" TL\n")
                        .append(MARGIN).append(' ').append(LETTER_HEIGHT - MARGIN - FONT_SIZE).append(" Td\n");
                int from = p * LINES_PER_PAGE;
                for (String line : lines.subList(from, Math.min(lines.size(), from + LINES_PER_PAGE))) {
                    content.append('<').append(HexFormat.of().formatHex(font.encode(printable(line, font))))
                            .append("> Tj T*\n");
                }
                content.append("ET\n");
                page.setContents(new PDStream(document,
                        new ByteArrayInputStream(content.toString().getBytes(StandardCharsets.US_ASCII))));
                document.addPage(page);
            }
            Files.createDirectories(file.getParent());
            document.save(file.toFile());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** The line with its trailing blanks dropped and each character the font cannot show as {@code ?}. */
    private static String printable(String line, PDType1Font font) {
        StringBuilder out = new StringBuilder();
        line.stripTrailing().codePoints().forEach(c -> {
            String s = new String(Character.toChars(c));
            out.append(Optional.of(s).filter(x -> encodable(font, x)).orElse("?"));
        });
        return out.toString();
    }

    private static boolean encodable(PDType1Font font, String s) {
        try {
            font.encode(s);
            return true;
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }
}
