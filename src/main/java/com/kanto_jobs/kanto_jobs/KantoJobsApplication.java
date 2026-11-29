package com.kanto_jobs.kanto_jobs;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class KantoJobsApplication {

	public static void main(String[] args) {
		TimeZone.setDefault(TimeZone.getTimeZone(ManilaTime.ZONE_ID));
		SpringApplication.run(KantoJobsApplication.class, args);
	}

}
