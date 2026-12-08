package com.colecturia.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Esta prueba verifica el arranque del contexto sin utilizar la base local del desarrollador.
@SpringBootTest(properties = "spring.autoconfigure.exclude="
        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }

}
