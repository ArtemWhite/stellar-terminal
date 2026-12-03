package com.artemwhite.satellite

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableScheduling
class SatelliteServiceApplication

fun main(args: Array<String>) {
    runApplication<SatelliteServiceApplication>(*args)
}
