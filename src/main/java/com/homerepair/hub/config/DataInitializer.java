package com.homerepair.hub.config;

import com.homerepair.hub.domain.Notification;
import com.homerepair.hub.domain.NotificationType;
import com.homerepair.hub.domain.Quote;
import com.homerepair.hub.domain.RepairRequest;
import com.homerepair.hub.domain.Role;
import com.homerepair.hub.domain.ServiceCategory;
import com.homerepair.hub.domain.User;
import com.homerepair.hub.repository.NotificationRepository;
import com.homerepair.hub.repository.QuoteRepository;
import com.homerepair.hub.repository.RepairRequestRepository;
import com.homerepair.hub.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final QuoteRepository quoteRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            UserRepository userRepository,
            RepairRequestRepository repairRequestRepository,
            QuoteRepository quoteRepository,
            NotificationRepository notificationRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.quoteRepository = quoteRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        String demoPasswordHash = passwordEncoder.encode("DemoPass123!");

        User alice = userRepository.save(new User(
                "Alice Johnson", "alice@example.com", demoPasswordHash,
                Role.CUSTOMER, "+1-555-0101", null, null
        ));
        User bob = userRepository.save(new User(
                "Bob Smith", "bob@example.com", demoPasswordHash,
                Role.PROVIDER, "+1-555-0201", "Downtown", "PLUMBING"
        ));
        User carol = userRepository.save(new User(
                "Carol Rivera", "carol@example.com", demoPasswordHash,
                Role.PROVIDER, "+1-555-0202", "Downtown", "PLUMBING"
        ));
        userRepository.save(new User(
                "Dan Lee", "dan@example.com", demoPasswordHash,
                Role.PROVIDER, "+1-555-0203", "Westside", "ELECTRICAL"
        ));

        LocalDate nextWeek = LocalDate.now().plusDays(5);

        RepairRequest plumbingJob = repairRequestRepository.save(new RepairRequest(
                alice,
                "Leaking kitchen sink pipe",
                "Steady drip under the P-trap when the kitchen faucet runs. Need inspection and replacement gasket or pipe.",
                ServiceCategory.PLUMBING,
                "Downtown",
                "742 Maple Avenue, Apt 4B",
                nextWeek
        ));

        repairRequestRepository.save(new RepairRequest(
                alice,
                "Living room outlet flickering",
                "South wall double outlet loses power intermittently when plugging in a vacuum.",
                ServiceCategory.ELECTRICAL,
                "Westside",
                "742 Maple Avenue, Apt 4B",
                nextWeek.plusDays(3)
        ));

        Quote bobQuote = quoteRepository.save(new Quote(
                plumbingJob, bob, new BigDecimal("145.00"), nextWeek,
                "Includes standard P-trap kit and pressure test."
        ));
        Quote carolQuote = quoteRepository.save(new Quote(
                plumbingJob, carol, new BigDecimal("130.00"), nextWeek.plusDays(1),
                "Licensed plumber; 90-day workmanship guarantee."
        ));

        notificationRepository.save(new Notification(
                alice, NotificationType.QUOTE_RECEIVED,
                "New quote received",
                "Bob Smith quoted $145.00 for \"Leaking kitchen sink pipe\".",
                "QUOTE", bobQuote.getId()
        ));
        notificationRepository.save(new Notification(
                alice, NotificationType.QUOTE_RECEIVED,
                "New quote received",
                "Carol Rivera quoted $130.00 for \"Leaking kitchen sink pipe\".",
                "QUOTE", carolQuote.getId()
        ));

        log.info("Seeded sample data: 1 customer, 3 providers, 2 open requests, 2 plumbing quotes.");
    }
}
