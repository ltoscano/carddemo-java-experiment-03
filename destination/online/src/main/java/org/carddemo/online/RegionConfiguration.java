package org.carddemo.online;

import jakarta.jms.ConnectionFactory;
import jakarta.jms.MessageProducer;
import jakarta.jms.Session;
import java.time.Clock;
import javax.sql.DataSource;
import org.carddemo.sharedcore.program.Programs;
import org.carddemo.sharedcore.program.Reply;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.core.JmsTemplate;

/** The region as Spring beans: the CSD, the file states, the region and its terminals. */
@Configuration(proxyBeanMethods = false)
class RegionConfiguration {

    @Bean
    Csd csd() {
        return Csd.installed();
    }

    @Bean
    FileStates fileStates(Csd csd) {
        return new FileStates(csd);
    }

    /** The clock of the tasks (ASKTIME, CURRENT-DATE): the time zone of the container. */
    @Bean
    Clock regionClock() {
        return Clock.systemDefaultZone();
    }

    /**
     * The queues of the broker. The messages of one task are put in one transacted JMS session, committed after the
     * task's database commit: all or none reach the broker, in order, and only for a committed task. If the broker
     * fails after the database commit, the messages are lost and the failure is reported (no two-phase commit; the
     * legacy's CICS and MQ shared one unit of work, which a database and a broker without XA cannot).
     */
    @Bean
    Region.Queues queues(ConnectionFactory connectionFactory) {
        JmsTemplate jms = new JmsTemplate(connectionFactory);
        jms.setSessionTransacted(true);
        return messages -> jms.execute((Session session) -> {
            for (Reply.Message m : messages) {
                try (MessageProducer producer = session.createProducer(session.createQueue(m.queue().strip()))) {
                    producer.send(session.createTextMessage(m.body()));
                }
            }
            session.commit();
            return null;
        }, true);
    }

    @Bean
    Region region(Csd csd, DataSource dataSource, FileStates fileStates, Region.Queues queues, Clock regionClock) {
        return new Region(csd, Programs::online, dataSource, fileStates, queues, regionClock);
    }

    @Bean
    Terminals terminals(Region region) {
        return new Terminals(region);
    }
}
