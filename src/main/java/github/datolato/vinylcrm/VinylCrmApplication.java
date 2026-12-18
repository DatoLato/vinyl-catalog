package github.datolato.vinylcrm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// Без исключения Spring Boot создаёт in-memory пользователя ради одного лога
// «Using generated security password» — в приложении только JWT, собственных
// пользователей не нужно.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class VinylCrmApplication {
    public static void main(String[] args) {
        SpringApplication.run(VinylCrmApplication.class, args);
    }
}
