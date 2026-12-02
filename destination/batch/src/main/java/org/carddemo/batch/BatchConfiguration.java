package org.carddemo.batch;

import java.nio.file.Path;
import java.time.Clock;
import javax.sql.DataSource;
import org.carddemo.batch.dataset.Catalog;
import org.carddemo.batch.runner.JobRunner;
import org.carddemo.batch.runner.LanguageEnvironment;
import org.carddemo.sharedcore.file.table.TableMap;
import org.carddemo.sharedcore.program.Platform;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The runner of the jobs and what it needs: the catalog of datasets (sequential files under
 * {@code carddemo.batch.datasets}, the volume {@code datasets} of the batch service; clusters as the tables of the
 * database), the spool folder of the job logs, the clock (the system clock unless the context gives a
 * {@link Clock}) and the platform services.
 */
@Configuration
public class BatchConfiguration {

    @Bean
    Catalog catalog(@Value("${carddemo.batch.datasets}") Path datasets, DataSource dataSource) {
        return new Catalog(datasets, TableMap.fromResource(), new JdbcTemplate(dataSource));
    }

    @Bean
    JobRunner jobRunner(Catalog catalog, DataSource dataSource, ObjectProvider<Clock> clock,
            @Value("${carddemo.batch.spool}") Path spool) {
        Platform platform = new LanguageEnvironment();
        return new JobRunner(catalog, dataSource, clock.getIfAvailable(Clock::systemDefaultZone), platform, spool);
    }
}
