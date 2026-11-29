package com.kanto_jobs.kanto_jobs;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.Arrays;
import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
public class KantoJobsApplication {

	public static void main(String[] args) {
		TimeZone.setDefault(TimeZone.getTimeZone(ManilaTime.ZONE_ID));
		boolean demoSeedRun = Arrays.asList(args).contains("--app.seed.admin-demo.enabled=true");
		SpringApplication application = new SpringApplication(KantoJobsApplication.class);
		if (demoSeedRun) {
			application.setWebApplicationType(WebApplicationType.NONE);
		}
		ConfigurableApplicationContext context = application.run(args);
		if (context.getEnvironment().getProperty("app.seed.admin-demo.enabled", Boolean.class, false)) {
			context.close();
		}
	}

}
