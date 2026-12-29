package com.example.Analitik.ETL.extrcat.Job;

import com.example.Analitik.ETL.extrcat.Transform.RawFinancialRecord;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.function.Supplier;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class ETLJobScheduler {

    private final ETLJobService etlJobService;

    private final Map<String, ScheduledFuture<?>> scheduledJobs =
            new ConcurrentHashMap<>();

    @Bean
    public TaskScheduler etlTaskScheduler() {

        ThreadPoolTaskScheduler scheduler =
                new ThreadPoolTaskScheduler();

        scheduler.setPoolSize(3);
        scheduler.setThreadNamePrefix("analitik-etl-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);

        scheduler.initialize();

        return scheduler;
    }

    public String scheduleImport(
            TaskScheduler etlTaskScheduler,
            String jobName,
            String cronExpression,
            Long companyId,
            Supplier<List<RawFinancialRecord>> recordSupplier
    ) {

        if (jobName == null || jobName.isBlank()) {
            throw new IllegalArgumentException(
                    "Job name cannot be empty"
            );
        }

        if (cronExpression == null ||
                cronExpression.isBlank()) {
            throw new IllegalArgumentException(
                    "Cron expression cannot be empty"
            );
        }

        if (companyId == null || recordSupplier == null) {
            throw new IllegalArgumentException(
                    "Company ID and record supplier are required"
            );
        }

        if (scheduledJobs.containsKey(jobName)) {
            throw new IllegalStateException(
                    "Job already scheduled: " + jobName
            );
        }

        ScheduledFuture<?> future =
                etlTaskScheduler.schedule(
                        () -> {

                            log.info(
                                    "Starting scheduled ETL job: {}",
                                    jobName
                            );

                            try {

                                List<RawFinancialRecord> records =
                                        recordSupplier.get();

                                etlJobService.execute(
                                        records,
                                        companyId
                                );

                            } catch (Exception e) {

                                log.error(
                                        "Scheduled ETL job failed: {}",
                                        jobName,
                                        e
                                );
                            }

                        },
                        new CronTrigger(cronExpression)
                );

        if (future == null) {
            throw new IllegalStateException(
                    "Could not schedule ETL job: " + jobName
            );
        }

        scheduledJobs.put(jobName, future);

        log.info(
                "ETL job scheduled: {} with cron: {}",
                jobName,
                cronExpression
        );

        return jobName;
    }

    public boolean cancelJob(String jobName) {

        ScheduledFuture<?> future =
                scheduledJobs.remove(jobName);

        if (future == null) {
            return false;
        }

        boolean cancelled = future.cancel(false);

        log.info(
                "ETL job cancellation: {}, result: {}",
                jobName,
                cancelled
        );

        return cancelled;
    }

    public boolean isScheduled(String jobName) {

        ScheduledFuture<?> future =
                scheduledJobs.get(jobName);

        return future != null && !future.isCancelled();
    }
}
