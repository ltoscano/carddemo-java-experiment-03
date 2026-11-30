package org.carddemo.cards.data;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.carddemo.sharedcore.codec.ColumnText;
import org.carddemo.sharedcore.compare.Comparators;
import org.carddemo.sharedcore.file.FileBarrier;
import org.flywaydb.core.Flyway;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One real PostgreSQL for the integration tests of this module, with the schema of the product: the migrations of
 * the loader, read from {@code ../loader} (the loader depends on this module, so this module cannot depend on it).
 * The image comes from the test service of compose.yaml (POSTGRES_IMAGE), as for every other module.
 */
final class TestDatabase {

    private static DataSource dataSource;

    private TestDatabase() {
    }

    static synchronized DataSource dataSource() {
        if (dataSource == null) {
            PostgreSQLContainer container = new PostgreSQLContainer(
                    DockerImageName.parse(digestOnly(required("POSTGRES_IMAGE"))).asCompatibleSubstituteFor("postgres"));
            container.start();
            Runtime.getRuntime().addShutdownHook(new Thread(container::stop));
            PGSimpleDataSource ds = new PGSimpleDataSource();
            ds.setUrl(container.getJdbcUrl());
            ds.setUser(container.getUsername());
            ds.setPassword(container.getPassword());
            Path migrations = Path.of("../loader/src/main/resources/db/migration").toAbsolutePath().normalize();
            if (!Files.isDirectory(migrations)) {
                throw new IllegalStateException("migrations of the loader not found at " + migrations);
            }
            Flyway.configure().dataSource(ds).locations("filesystem:" + migrations).load().migrate();
            dataSource = ds;
        }
        return dataSource;
    }

    static JdbcTemplate jdbc() {
        return new JdbcTemplate(dataSource());
    }

    static void empty() {
        jdbc().execute("TRUNCATE cards.carddata, cards.cardxref RESTART IDENTITY");
    }

    /** The legacy tree, mounted read-only by the test service of compose.yaml. */
    static Path legacy() {
        return Path.of(required("LEGACY_DIR"));
    }

    /** The records of a sample file of fixed length, as cp037 text (the fields of these two files are text or unsigned zoned digits). */
    static List<byte[]> records(String sample, int length) {
        try {
            byte[] all = Files.readAllBytes(legacy().resolve(sample));
            List<byte[]> out = new ArrayList<>();
            for (int i = 0; i < all.length; i += length) {
                out.add(Arrays.copyOfRange(all, i, i + length));
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String text(byte[] record, int from, int to) {
        return Comparators.EBCDIC.decode(Arrays.copyOfRange(record, from, to));
    }

    /**
     * Loads the card master sample as the loader does (one row per record, in file order, decision S11), with plain
     * SQL, so that what is tested is not used to set up.
     */
    static void loadCardData() {
        for (byte[] r : records("app/data/EBCDIC/AWS.M2.CARDDEMO.CARDDATA.PS", 150)) {
            jdbc().update("INSERT INTO cards.carddata (card_num, card_acct_id, card_cvv_cd, card_embossed_name, card_expiraion_date,"
                    + " card_active_status, filler_bytes) VALUES (?, ?::numeric, ?::numeric, ?, ?, ?, ?)",
                    ColumnText.toColumn(text(r, 0, 16)), text(r, 16, 27), text(r, 27, 30), ColumnText.toColumn(text(r, 30, 80)),
                    ColumnText.toColumn(text(r, 80, 90)), ColumnText.toColumn(text(r, 90, 91)), Arrays.copyOfRange(r, 91, 150));
        }
    }

    static void loadCardXref() {
        for (byte[] r : records("app/data/EBCDIC/AWS.M2.CARDDEMO.CARDXREF.PS", 50)) {
            jdbc().update("INSERT INTO cards.cardxref (xref_card_num, xref_cust_id, xref_acct_id, filler_bytes) VALUES (?, ?::numeric, ?::numeric, ?)",
                    ColumnText.toColumn(text(r, 0, 16)), text(r, 16, 25), text(r, 25, 36), Arrays.copyOfRange(r, 36, 50));
        }
    }

    /** CEMT SET FIL(...) CLO / OPE, in memory: the barrier of decision S5 as the programs see it. */
    static final class Barrier implements FileBarrier {
        private final Set<String> closed = new HashSet<>();

        @Override
        public boolean isOpenForOnline(String fileName) {
            return !closed.contains(fileName);
        }

        @Override
        public void close(String fileName) {
            closed.add(fileName);
        }

        @Override
        public void open(String fileName) {
            closed.remove(fileName);
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is not set: run the tests with 'docker compose --profile test run --rm test'");
        }
        return value;
    }

    /** {@code name:tag@sha256:d} becomes {@code name@sha256:d}, as in the loader's tests. */
    private static String digestOnly(String reference) {
        int at = reference.indexOf("@sha256:");
        if (at < 0) {
            throw new IllegalStateException("image reference without digest: " + reference);
        }
        String name = reference.substring(0, at);
        int colon = name.lastIndexOf(':');
        if (colon > name.lastIndexOf('/')) {
            name = name.substring(0, colon);
        }
        return name + reference.substring(at);
    }
}
