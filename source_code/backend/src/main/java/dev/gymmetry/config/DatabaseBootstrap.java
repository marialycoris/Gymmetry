package dev.gymmetry.config;

import dev.gymmetry.db.SchemaInitializer;
import dev.gymmetry.domain.Admin;
import dev.gymmetry.repository.UserRepository;
import dev.gymmetry.service.AuthService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the schema and seeds the default admin account when the application starts. */
@Component
public class DatabaseBootstrap implements ApplicationRunner {

    private final AuthService authService;
    private final UserRepository userRepo;
    private final Admin rootAdmin;

    public DatabaseBootstrap(AuthService authService, UserRepository userRepo, Admin rootAdmin) {
        this.authService = authService;
        this.userRepo = userRepo;
        this.rootAdmin = rootAdmin;
    }

    @Override
    public void run(ApplicationArguments args) {
        SchemaInitializer.initialize();
        if (userRepo.findByUsername("admin") == null) {
            authService.createUser("admin", "admin123", rootAdmin);
            System.out.println("  ✓ Admin seeded");
        }
    }
}
