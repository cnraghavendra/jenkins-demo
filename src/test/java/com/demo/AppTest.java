package com.demo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AppTest {

    @Test
    void testMessage() {
        assertEquals(
            "Hello Jenkins Distributed Pipelines",
            App.message()
        );
    }
}
