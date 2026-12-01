package org.carddemo.loader;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.carddemo.loader.TableMap.Table;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Entry point of the loader application. It always applies the migrations (Flyway), then:
 *
 * <pre>
 *   (no argument)                  nothing else
 *   load                           every table of tables.json that has sample data and is empty is loaded from the
 *                                  legacy file under $LEGACY_DIR (default /legacy, mounted read-only); a table that
 *                                  already holds rows is reported and left as it is; then, under the same rule, the
 *                                  rows the DB2 control cards insert ({@link Db2InsertCards})
 *   unload &lt;schema.table&gt; &lt;file&gt;   the rows of the table written as records, in key order
 * </pre>
 */
@SpringBootApplication
public class LoaderApplication {

    public static void main(String[] args) {
        System.exit(SpringApplication.exit(SpringApplication.run(LoaderApplication.class, args)));
    }

    @Bean
    ApplicationRunner commands(JdbcTemplate jdbc) {
        return args -> run(args, new KeyedFileLoader(jdbc), TableMap.fromResource(), new Db2InsertCards(jdbc));
    }

    static void run(ApplicationArguments args, KeyedFileLoader loader, TableMap map, Db2InsertCards cards) throws Exception {
        List<String> words = args.getNonOptionArgs();
        if (words.isEmpty()) {
            return;
        }
        switch (words.getFirst()) {
            case "load" -> {
                Path legacy = Path.of(System.getenv().getOrDefault("LEGACY_DIR", "/legacy"));
                for (Table t : map.tables()) {
                    if (t.sample() == null) {
                        System.out.println("loader: " + t.qualifiedName() + ": no sample data in the legacy");
                    } else if (loader.count(t) > 0) {
                        System.out.println("loader: " + t.qualifiedName() + ": already holds " + loader.count(t) + " rows, left as it is");
                    } else {
                        int n = loader.load(t, legacy.resolve(t.sample()));
                        System.out.println("loader: " + t.qualifiedName() + ": " + n + " rows from " + t.sample());
                    }
                }
                cards.load(legacy);
            }
            case "unload" -> {
                if (words.size() != 3) {
                    throw new IllegalArgumentException("usage: unload <schema.table> <file>");
                }
                Table t = map.table(words.get(1));
                try (OutputStream out = Files.newOutputStream(Path.of(words.get(2)))) {
                    System.out.println("loader: " + t.qualifiedName() + ": " + loader.unload(t, out) + " records to " + words.get(2));
                }
            }
            default -> throw new IllegalArgumentException("unknown command " + words.getFirst() + " (load, unload)");
        }
    }
}
