package com.coworkhub.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

@Configuration
public class ClockConfig {

    @Bean
    @Qualifier("systemClock")
    Clock systemClock(@Value("${app.zona-horaria}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }

    @Bean
    @Primary
    @Qualifier("businessClock")
    Clock businessClock(
            DataSource dataSource,
            @Qualifier("systemClock") Clock systemClock,
            @Value("${app.reloj.modo}") String mode,
            @Value("${app.reloj.hora-demo}") String demoTime,
            @Value("${app.zona-horaria}") String zone
    ) {
        if ("sistema".equalsIgnoreCase(mode)) {
            return systemClock;
        }
        if (!"demo".equalsIgnoreCase(mode)) {
            throw new IllegalStateException("app.reloj.modo debe ser demo o sistema");
        }
        ZoneId zoneId = ZoneId.of(zone);
        LocalDate date = LocalDate.now(systemClock);
        try (var connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT CURDATE()")) {
            if (rs.next()) {
                Date sqlDate = rs.getDate(1);
                if (sqlDate != null) {
                    date = sqlDate.toLocalDate();
                }
            }
        } catch (Exception ignored) {
            // tests without MySQL keep the JVM date
        }
        LocalTime time = LocalTime.parse(demoTime);
        ZonedDateTime fixed = ZonedDateTime.of(date, time, zoneId);
        return Clock.fixed(fixed.toInstant(), zoneId);
    }
}
