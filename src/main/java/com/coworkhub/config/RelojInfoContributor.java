package com.coworkhub.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
public class RelojInfoContributor implements InfoContributor {

    private final Clock businessClock;

    public RelojInfoContributor(@Qualifier("businessClock") Clock businessClock) {
        this.businessClock = businessClock;
    }

    @Override
    public void contribute(Info.Builder builder) {
        LocalDateTime now = LocalDateTime.now(businessClock);
        builder.withDetail("ahora", now.toString());
        builder.withDetail("fecha", now.toLocalDate().toString());
    }
}
