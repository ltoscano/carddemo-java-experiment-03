package org.carddemo.batch;

import java.time.Duration;
import org.carddemo.batch.intrdr.InternalReader;
import org.carddemo.batch.intrdr.JobsQueue;
import org.carddemo.batch.runner.JobResult;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

/**
 * {@code --job=NAME} on the command line runs that job once and ends the application with the job's condition code
 * (the highest return code of its steps, at most 255), or 255 after an abend or a JCL error. The jobs a step of it
 * submitted through the internal reader ({@code INTRDRJ1.JCL:17-18}) are run before the application ends; their
 * condition codes are not the job's, as on z/OS. {@code --internal-reader} reads the queue JOBS of the broker and runs
 * the jobs written there ({@code CORPT00C.cbl:462-535}) until the application is stopped. Without either the
 * application starts and ends, running nothing: when the jobs run is the schedule's business (unit
 * {@code batch-schedule}).
 */
@Component
public class JobCommand implements ApplicationRunner, ExitCodeGenerator {

    private final BatchJobs jobs;
    private final InternalReader internalReader;
    private final JobsQueue jobsQueue;
    private int exitCode;

    public JobCommand(BatchJobs jobs, InternalReader internalReader, JobsQueue jobsQueue) {
        this.jobs = jobs;
        this.internalReader = internalReader;
        this.jobsQueue = jobsQueue;
    }

    @Override
    public void run(ApplicationArguments args) throws InterruptedException {
        if (args.containsOption("job")) {
            for (String name : args.getOptionValues("job")) {
                JobExecution execution = jobs.launch(name);
                JobResult result = jobs.result(execution.getId());
                System.out.println(name + " ENDED " + result.exitCode());
                exitCode = Math.max(exitCode, result.failure().isPresent() ? 255 : Math.min(255, result.highestReturnCode()));
            }
            while (!internalReader.awaitIdle(Duration.ofMinutes(1))) {
                System.out.println("waiting for the jobs read by the internal reader");
            }
        }
        if (args.containsOption("internal-reader")) {
            jobsQueue.start();
            jobsQueue.awaitStop();
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
