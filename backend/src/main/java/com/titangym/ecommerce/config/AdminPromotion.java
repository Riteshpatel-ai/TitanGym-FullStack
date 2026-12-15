package com.titangym.ecommerce.config;

import com.titangym.ecommerce.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/**
 * Promotes the users named in {@code app.admin-usernames} (env {@code ADMIN_USERNAMES}, comma-separated) to ADMIN
 * at startup. Idempotent; never demotes anyone; unknown names are ignored (they can register later and the next
 * start promotes them). Only counts are logged.
 */
@Component
public class AdminPromotion implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminPromotion.class);

    private final UserRepository userRepository;
    private final List<String> usernames;

    public AdminPromotion(UserRepository userRepository, @Value("${app.admin-usernames:}") String adminUsernames) {
        this.userRepository = userRepository;
        this.usernames = Arrays.stream(adminUsernames == null ? new String[0] : adminUsernames.split(","))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .distinct()
                .toList();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usernames.isEmpty()) {
            return;
        }
        int promoted = userRepository.promoteToAdmin(usernames);
        log.info("admin_promotion listed={} promoted={}", usernames.size(), promoted);
    }
}
