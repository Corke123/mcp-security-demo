package com.productdock.conferenceapp;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

public class ModularityTest {

    @Test
    void verifiesModularStructure() {
        ApplicationModules.of(ConferenceAppApplication.class).verify();
    }
}
