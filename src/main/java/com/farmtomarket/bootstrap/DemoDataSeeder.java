package com.farmtomarket.bootstrap;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.farmtomarket.bootstrap.DemoDataService.SeedContext;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private final DemoDataService demoDataService;

    @Override
    public void run(ApplicationArguments args) {
        SeedContext context = demoDataService.seedCatalogue();
        if (context == null) {
            log.info("Demo data already present - seeder skipped.");
            return;
        }
        log.info("Demo accounts ready:");
        log.info("  admin@farmtomarket.rw / Admin@12345");
        log.info("  alice@farmtomarket.rw / Farmer@12345 (Kigali Fresh Produce)");
        log.info("  eric@farmtomarket.rw / Farmer@12345 (Musanze Highland Farms)");
        log.info("  buyer@farmtomarket.rw / Buyer@12345 (Kigali Grocers Ltd)");
        log.info("  household@farmtomarket.rw / Buyer@12345");
        try {
            demoDataService.seedSampleOrder(context);
        } catch (RuntimeException ex) {
            log.warn("Sample order seeding skipped: {}", ex.getMessage());
        }
    }
}
