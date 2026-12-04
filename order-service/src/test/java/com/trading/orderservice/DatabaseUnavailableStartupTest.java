package com.trading.orderservice;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.ConnectException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

class DatabaseUnavailableStartupTest {

    @Test
    void applicationRefusesToStartWhenDatabaseIsUnreachable() {
        var application = new SpringApplicationBuilder(OrderServiceApplication.class)
                .web(WebApplicationType.NONE);

        // Port 1 on loopback: nothing listens there, so the connection is refused.
        assertThatThrownBy(() -> application
                        .run(
                                "--spring.datasource.url=jdbc:postgresql://127.0.0.1:1/trading",
                                "--spring.datasource.username=nobody",
                                "--spring.datasource.password=nothing")
                        .close())
                .hasRootCauseInstanceOf(ConnectException.class);
    }
}
