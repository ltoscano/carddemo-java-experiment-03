package org.carddemo.batch;

import org.carddemo.batch.runner.JobResult;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

/**
 * {@code --job=NAME} on the command line runs that job once and ends the application with the job's condition code
 * (the highest return code of its steps, at most 255), or 255 after an abend or a JCL error. Without it the
 * application starts and ends, running nothing: when the jobs run is the schedule's business (unit
 * {@code batch-schedule}).
 */
@Component
public class JobCommand implements ApplicationRunner, ExitCodeGenerator {

    private final BatchJobs jobs;
    private int exitCode;

    public JobCommand(BatchJobs jobs) {
        this.jobs = jobs;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.containsOption("job")) {
            return;
        }
        for (String name : args.getOptionValues("job")) {
            JobExecution execution = jobs.launch(name);
            JobResult result = jobs.result(execution.getId());
            System.out.println(name + " ENDED " + result.exitCode());
            exitCode = Math.max(exitCode, result.failure().isPresent() ? 255 : Math.min(255, result.highestReturnCode()));
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
