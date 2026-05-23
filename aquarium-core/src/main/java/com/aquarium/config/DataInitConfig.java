package com.aquarium.config;

import com.aquarium.entity.Tank;
import com.aquarium.repository.TankRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class DataInitConfig {

    @Bean
    CommandLineRunner initTanks(TankRepository repository) {
        return args -> {
            if (repository.count() > 0) return;
            List<Tank> seeds = List.of(
                    build("TANK-001", "客厅金鱼缸", 6.5, 8.0, 22.0, 28.0, 0.3),
                    build("TANK-002", "书房龙鱼缸", 6.5, 7.5, 26.0, 30.0, 0.2),
                    build("TANK-003", "阳台水草缸", 6.0, 7.0, 22.0, 26.0, 0.2),
                    build("TANK-004", "儿童房热带鱼缸", 6.8, 7.8, 24.0, 28.0, 0.3)
            );
            repository.saveAll(seeds);
        };
    }

    private Tank build(String code, String name,
                       double phMin, double phMax,
                       double tempMin, double tempMax,
                       double nitriteMax) {
        Tank t = new Tank();
        t.setCode(code);
        t.setName(name);
        t.setPhMin(phMin);
        t.setPhMax(phMax);
        t.setTempMin(tempMin);
        t.setTempMax(tempMax);
        t.setNitriteMax(nitriteMax);
        return t;
    }
}
