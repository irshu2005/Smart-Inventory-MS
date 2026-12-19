package com.smartinventory.config;

import com.smartinventory.entity.ApplicationLog;
import com.smartinventory.entity.LoginUser;
import com.smartinventory.repository.ApplicationLogRepository;
import com.smartinventory.repository.LoginUserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class DataInitializer implements CommandLineRunner {

    private final LoginUserRepository loginUserRepository;
    private final ApplicationLogRepository applicationLogRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(LoginUserRepository loginUserRepository,
                           ApplicationLogRepository applicationLogRepository,
                           PasswordEncoder passwordEncoder) {
        this.loginUserRepository = loginUserRepository;
        this.applicationLogRepository = applicationLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (loginUserRepository.countByStatusFlag(1) == 0) {
            LoginUser user = new LoginUser();
            user.setStatusFlag(1);
            user.setUsername("ADMIN");
            user.setPassword(passwordEncoder.encode("ADMIN"));
            user.setLastModifiedDate(new Date());
            loginUserRepository.save(user);
        }

        ApplicationLog log = new ApplicationLog();
        log.setDateTime(new Date());
        log.setMessage("Application Started");
        log.setStatusFlag(1);
        applicationLogRepository.save(log);
    }
}
