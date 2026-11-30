package com.trinet.hw.bss.datasetup.config;

import com.trinet.hw.bss.datasetup.security.Actor;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import net.javacrumbs.shedlock.core.DefaultLockingTaskExecutor;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.LockingTaskExecutor;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT2H")
@EnableJpaAuditing(auditorAwareRef = "auditor", dateTimeProviderRef = "auditTime")
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
public class PersistenceConfig {

    @Bean
    Clock clock(SetupProperties props) {
        return Clock.system(java.time.ZoneId.of(props.businessTimezone()));
    }

    @Bean
    AuditorAware<String> auditor() {
        return () -> Optional.of(Actor.current().id());
    }

    @Bean
    DateTimeProvider auditTime(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }

    /** Same lock taken on demand (re-pull) so it never overlaps a scheduled load or activation. */
    @Bean
    LockingTaskExecutor lockingTaskExecutor(LockProvider lockProvider) {
        return new DefaultLockingTaskExecutor(lockProvider);
    }

    /** Scheduler run lock (TDD OI-28): one load/activation at a time across nodes. */
    @Bean
    LockProvider lockProvider(JdbcTemplate jdbc) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(jdbc)
                .usingDbTime()
                .build());
    }
}
