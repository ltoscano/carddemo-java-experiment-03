package org.carddemo.batch.dataset;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.carddemo.sharedcore.file.table.TableMap;
import org.carddemo.sharedcore.file.table.TableMap.Table;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Where every dataset a job names is kept: the catalog of the system.
 *
 * <ul>
 *   <li>A VSAM cluster that has a table in {@code data/tables.json} (packaged unchanged in the shared core, decision
 *       D17; its {@code entity} is the cluster name) is that table. A path over an alternate index of the cluster
 *       ({@code AWS.M2.CARDDEMO.CARDXREF.VSAM.AIX.PATH}, {@code legacy/app/jcl/INTCALC.jcl:31-32}) is the table of
 *       its base cluster ({@code ...CARDXREF.VSAM.KSDS}): the table answers reads by the alternate key itself.</li>
 *   <li>Whether a cluster is defined is kept here, in memory, for the life of the runner (decision JR3). Every
 *       cluster starts defined, as the loader creates every table; IDCAMS DELETE removes its rows and marks it not
 *       defined, DEFINE marks it defined again ({@code legacy/app/jcl/TRANBKP.jcl} STEP05 then STEP10). An alternate
 *       index is deleted with its base cluster and is not defined again by a DEFINE of the cluster.</li>
 *   <li>Any other dataset is a file under the root folder, named as the dataset; a generation of a generation data
 *       group is {@code <base>/G<nnnn>V00} under the root, as z/OS names generations.</li>
 * </ul>
 */
public final class Catalog {

    private static final Pattern GENERATION = Pattern.compile("G(\\d{4})V00");

    private final Path root;
    private final TableMap tables;
    private final JdbcTemplate jdbc;
    private final Map<String, Boolean> clusterDefined = new HashMap<>();
    private final Map<String, Boolean> indexDefined = new HashMap<>();

    public Catalog(Path root, TableMap tables, JdbcTemplate jdbc) {
        this.root = root;
        this.tables = tables;
        this.jdbc = jdbc;
    }

    public Path root() {
        return root;
    }

    public TableMap tables() {
        return tables;
    }

    public JdbcTemplate jdbc() {
        return jdbc;
    }

    /** The table of a cluster name or of a path over one of its alternate indexes; empty for any other dataset. */
    public Optional<Table> table(String dsn) {
        return tables.tables().stream().filter(t -> t.entity().equals(baseCluster(dsn))).findFirst();
    }

    /** {@code X.AIX.PATH} and {@code X.AIX} are over cluster {@code X.KSDS}; any other name is itself. */
    static String baseCluster(String dsn) {
        if (dsn.endsWith(".AIX.PATH")) {
            return dsn.substring(0, dsn.length() - ".AIX.PATH".length()) + ".KSDS";
        }
        if (dsn.endsWith(".AIX")) {
            return dsn.substring(0, dsn.length() - ".AIX".length()) + ".KSDS";
        }
        return dsn;
    }

    /** Whether {@code dsn} names an alternate index (not its path) of a cluster that has a table. */
    public boolean isAlternateIndex(String dsn) {
        return dsn.endsWith(".AIX") && table(dsn).isPresent();
    }

    public synchronized boolean clusterDefined(String dsn) {
        return clusterDefined.getOrDefault(table(dsn).orElseThrow().entity(), true);
    }

    public synchronized boolean alternateIndexDefined(String dsn) {
        String base = table(dsn).orElseThrow().entity();
        return indexDefined.getOrDefault(base, clusterDefined.getOrDefault(base, true));
    }

    /** IDCAMS DELETE of a cluster: its records go, and with it its alternate indexes. */
    public synchronized void deleteCluster(String dsn) {
        Table t = table(dsn).orElseThrow();
        jdbc.execute("TRUNCATE " + t.qualifiedName());
        clusterDefined.put(t.entity(), false);
        indexDefined.put(t.entity(), false);
    }

    public synchronized void deleteAlternateIndex(String dsn) {
        indexDefined.put(table(dsn).orElseThrow().entity(), false);
    }

    /** IDCAMS DEFINE CLUSTER: an empty cluster. */
    public synchronized void defineCluster(String dsn) {
        Table t = table(dsn).orElseThrow();
        jdbc.execute("TRUNCATE " + t.qualifiedName());
        clusterDefined.put(t.entity(), true);
    }

    /** Marks a cluster defined (an OPEN OUTPUT of a program allocated it). */
    public synchronized void clusterAllocated(String dsn) {
        clusterDefined.put(table(dsn).orElseThrow().entity(), true);
    }

    /** The file of a dataset that is not a cluster. */
    public Path file(String dsn) {
        return root.resolve(dsn);
    }

    /** The file of absolute generation {@code number} of group {@code base}. */
    public Path generation(String base, int number) {
        return root.resolve(base).resolve(String.format("G%04dV00", number));
    }

    /** The highest generation catalogued in the group; 0 when it has none. */
    public int latestGeneration(String base) {
        Path dir = root.resolve(base);
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> GENERATION.matcher(p.getFileName().toString())).filter(Matcher::matches)
                    .mapToInt(m -> Integer.parseInt(m.group(1))).max().orElse(0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
