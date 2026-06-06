package com.leadfix.telegram;

import com.leadfix.activity.entity.ActivityType;
import com.leadfix.activity.repository.ActivityRepository;
import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.device.repository.DeviceRepository;
import com.leadfix.lead.dto.LeadCreateRequest;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.lead.service.LeadService;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.reminder.repository.ReminderRepository;
import com.leadfix.telegram.config.TelegramProperties;
import com.leadfix.telegram.service.ReminderNotificationService;
import com.leadfix.telegram.service.TelegramClient;
import com.leadfix.telegram.service.TelegramInlineButton;
import com.leadfix.telegram.service.TelegramNotificationException;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixtelegram;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "leadfix.jwt.secret=test-secret-with-at-least-32-characters",
        "leadfix.jwt.issuer=leadfix-test",
        "leadfix.jwt.access-token-ttl-minutes=20",
        "leadfix.jwt.refresh-token-ttl-days=14",
        "app.rate-limit.enabled=false",
        "app.telegram.enabled=true",
        "app.telegram.bot-token=test-token",
        "app.telegram.chat-id=test-chat",
        "app.telegram.mini-app-url=https://t.me/LeadFixWorkspaceBot/app",
        "app.telegram.reminder-initial-delay-ms=3600000"
})
class ReminderNotificationIntegrationTests {

    private static final AtomicLong COUNTER = new AtomicLong();

    @Autowired
    private ReminderNotificationService notificationService;

    @Autowired
    private TelegramProperties telegramProperties;

    @Autowired
    private FakeTelegramClient telegramClient;

    @Autowired
    private ReminderRepository reminderRepository;

    @Autowired
    private ActivityRepository activityRepository;

    @Autowired
    private LeadRepository leadRepository;

    @Autowired
    private LeadService leadService;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    @BeforeEach
    void setUp() {
        activityRepository.deleteAll();
        reminderRepository.deleteAll();
        leadRepository.deleteAll();
        deviceRepository.deleteAll();
        clientRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        telegramClient.reset();
        telegramProperties.setEnabled(true);
        telegramProperties.setBotToken("test-token");
        telegramProperties.setChatId("test-chat");
    }

    @Test
    void serviceFindsDueOpenRemindersAndSendsNotifications() {
        Reminder due = createReminder(ReminderStatus.OPEN, Instant.now().minusSeconds(60));
        createReminder(ReminderStatus.OPEN, Instant.now().plusSeconds(3600));

        int processed = notificationService.sendDueReminderNotifications();

        Reminder updated = reminderRepository.findById(due.getId()).orElseThrow();
        assertThat(processed).isEqualTo(1);
        assertThat(telegramClient.messages()).hasSize(1);
        assertThat(telegramClient.chatIds()).containsExactly("test-chat");
        assertThat(telegramClient.messages().getFirst())
                .contains("LeadFix Reminder")
                .contains("Title: Call customer")
                .contains("Note:\nFollow up about repair")
                .contains("Lead: Alice Customer - iPhone 13")
                .contains("Lead problem:\nScreen replacement")
                .contains("Client: Alice Customer")
                .contains("Assigned: Unassigned")
                .contains("Status: OPEN");
        assertThat(telegramClient.buttons())
                .extracting(TelegramInlineButton::url)
                .contains(
                        "https://t.me/LeadFixWorkspaceBot/app?startapp=lead_" + due.getLead().getId(),
                        "https://t.me/LeadFixWorkspaceBot/app?startapp=repair_" + due.getLead().getPublicStatusToken()
                );
        assertThat(telegramClient.buttons())
                .extracting(TelegramInlineButton::text)
                .containsExactly("Open Lead", "Open Repair Status");
        assertThat(updated.getNotificationSentAt()).isNotNull();
        assertThat(updated.getNotificationError()).isNull();
        assertThat(updated.getNotificationAttempts()).isEqualTo(1);
        assertThat(activityRepository.findAll())
                .anyMatch(activity -> activity.getType() == ActivityType.REMINDER_NOTIFICATION_SENT);
    }

    @Test
    void completedRemindersAreIgnored() {
        Reminder completed = createReminder(ReminderStatus.OPEN, Instant.now().minusSeconds(60));
        completed.changeStatus(ReminderStatus.COMPLETED);
        reminderRepository.save(completed);

        int processed = notificationService.sendDueReminderNotifications();

        Reminder updated = reminderRepository.findById(completed.getId()).orElseThrow();
        assertThat(processed).isZero();
        assertThat(telegramClient.messages()).isEmpty();
        assertThat(updated.getNotificationSentAt()).isNull();
        assertThat(updated.getNotificationAttempts()).isZero();
    }

    @Test
    void alreadyNotifiedRemindersAreIgnored() {
        Reminder reminder = createReminder(ReminderStatus.OPEN, Instant.now().minusSeconds(60));
        reminder.markNotificationSent(Instant.now().minusSeconds(30));
        reminderRepository.save(reminder);

        int processed = notificationService.sendDueReminderNotifications();

        Reminder updated = reminderRepository.findById(reminder.getId()).orElseThrow();
        assertThat(processed).isZero();
        assertThat(telegramClient.messages()).isEmpty();
        assertThat(updated.getNotificationAttempts()).isEqualTo(1);
    }

    @Test
    void failedNotificationIncrementsAttemptsAndStoresError() {
        Reminder reminder = createReminder(ReminderStatus.OPEN, Instant.now().minusSeconds(60));
        telegramClient.failWith("Telegram API returned HTTP 500");

        int processed = notificationService.sendDueReminderNotifications();

        Reminder updated = reminderRepository.findById(reminder.getId()).orElseThrow();
        assertThat(processed).isEqualTo(1);
        assertThat(updated.getNotificationSentAt()).isNull();
        assertThat(updated.getNotificationAttempts()).isEqualTo(1);
        assertThat(updated.getNotificationError()).isEqualTo("Telegram API returned HTTP 500");
        assertThat(activityRepository.findAll())
                .anyMatch(activity -> activity.getType() == ActivityType.REMINDER_NOTIFICATION_FAILED);
    }

    @Test
    void disabledTelegramDoesNotSend() {
        Reminder reminder = createReminder(ReminderStatus.OPEN, Instant.now().minusSeconds(60));
        telegramProperties.setEnabled(false);

        int processed = notificationService.sendDueReminderNotifications();

        Reminder updated = reminderRepository.findById(reminder.getId()).orElseThrow();
        assertThat(processed).isZero();
        assertThat(telegramClient.messages()).isEmpty();
        assertThat(updated.getNotificationSentAt()).isNull();
        assertThat(updated.getNotificationAttempts()).isZero();
    }

    @Test
    void blankMiniAppUrlKeepsNotificationTextOnly() {
        Reminder due = createReminder(ReminderStatus.OPEN, Instant.now().minusSeconds(60));
        telegramProperties.setMiniAppUrl(" ");

        int processed = notificationService.sendDueReminderNotifications();

        assertThat(processed).isEqualTo(1);
        assertThat(telegramClient.messages()).hasSize(1);
        assertThat(telegramClient.buttons()).isEmpty();
        Reminder updated = reminderRepository.findById(due.getId()).orElseThrow();
        assertThat(updated.getNotificationSentAt()).isNotNull();
    }

    @Test
    void dueReminderGoesToAssignedUserTelegramChatIdWhenLinked() {
        TestData data = createData();
        data.user().linkTelegram(777L, 999L, "techuser", "Tech", "User", null);
        userRepository.save(data.user());
        Reminder reminder = reminderRepository.save(new Reminder(
                data.company(),
                data.lead(),
                data.client(),
                data.user(),
                "Call customer",
                "Follow up about repair",
                Instant.now().minusSeconds(60),
                data.user()
        ));

        int processed = notificationService.sendDueReminderNotifications();

        assertThat(processed).isEqualTo(1);
        assertThat(telegramClient.chatIds()).containsExactly("999");
        assertThat(reminderRepository.findById(reminder.getId()).orElseThrow().getNotificationSentAt()).isNotNull();
    }

    @Test
    void dueReminderSendsToLinkedAssigneesAndOwnerFallbackForMissingTelegram() {
        TestData data = createData();
        data.user().linkTelegram(101L, 111L, "owneruser", "Jane", "Owner", null);
        userRepository.save(data.user());
        User linkedTech = userRepository.save(new User(data.company(), "linked-tech@example.com", "hash", "Linked Tech", UserRole.TECHNICIAN));
        linkedTech.linkTelegram(202L, 222L, "linkedtech", "Linked", "Tech", null);
        userRepository.save(linkedTech);
        User unlinkedTech = userRepository.save(new User(data.company(), "unlinked-tech@example.com", "hash", "Unlinked Tech", UserRole.TECHNICIAN));

        Reminder reminder = reminderRepository.save(new Reminder(
                data.company(),
                data.lead(),
                data.client(),
                linkedTech,
                "Call customer",
                "Follow up about repair",
                Instant.now().minusSeconds(60),
                data.user()
        ));
        reminder.replaceAssignees(List.of(linkedTech, unlinkedTech), data.user());
        reminderRepository.save(reminder);

        int processed = notificationService.sendDueReminderNotifications();

        assertThat(processed).isEqualTo(1);
        assertThat(telegramClient.chatIds()).containsExactly("222", "111");
        assertThat(telegramClient.messages().get(1))
                .contains("Telegram not linked for: Unlinked Tech <unlinked-tech@example.com>");
        assertThat(reminderRepository.findById(reminder.getId()).orElseThrow().getNotificationSentAt()).isNotNull();
    }

    @Test
    void reminderNotificationTrimsLongDescriptionPreview() {
        TestData data = createData();
        String longDescription = "A".repeat(450) + "SHOULD_NOT_APPEAR";
        Reminder reminder = reminderRepository.save(new Reminder(
                data.company(),
                data.lead(),
                data.client(),
                data.user(),
                "Call customer",
                longDescription,
                Instant.now().minusSeconds(60),
                data.user()
        ));

        int processed = notificationService.sendDueReminderNotifications();

        assertThat(processed).isEqualTo(1);
        assertThat(telegramClient.messages().getFirst())
                .contains("Note:\n" + "A".repeat(400) + "...")
                .doesNotContain("SHOULD_NOT_APPEAR");
        assertThat(reminderRepository.findById(reminder.getId()).orElseThrow().getNotificationSentAt()).isNotNull();
    }

    @Test
    void globalChatFallbackIsUsedWhenAssignedUserIsNotLinked() {
        TestData data = createData();
        Reminder reminder = reminderRepository.save(new Reminder(
                data.company(),
                data.lead(),
                data.client(),
                data.user(),
                "Call customer",
                "Follow up about repair",
                Instant.now().minusSeconds(60),
                data.user()
        ));

        int processed = notificationService.sendDueReminderNotifications();

        assertThat(processed).isEqualTo(1);
        assertThat(telegramClient.chatIds()).containsExactly("test-chat");
        assertThat(reminderRepository.findById(reminder.getId()).orElseThrow().getNotificationSentAt()).isNotNull();
    }

    @Test
    void missingPersonalAndGlobalChatRecordsFailure() {
        Reminder reminder = createReminder(ReminderStatus.OPEN, Instant.now().minusSeconds(60));
        telegramProperties.setChatId("");

        int processed = notificationService.sendDueReminderNotifications();

        Reminder updated = reminderRepository.findById(reminder.getId()).orElseThrow();
        assertThat(processed).isEqualTo(1);
        assertThat(telegramClient.messages()).isEmpty();
        assertThat(updated.getNotificationSentAt()).isNull();
        assertThat(updated.getNotificationError()).isEqualTo("No Telegram recipient available");
    }

    @Test
    void leadAssignmentSendsNotificationToAssignedUser() {
        TestData data = createData();
        User technician = userRepository.save(new User(
                data.company(),
                "telegram-assigned-tech@example.com",
                "hash",
                "Assigned Tech",
                UserRole.TECHNICIAN
        ));
        technician.linkTelegram(888L, 444L, "assignedtech", "Assigned", "Tech", null);
        userRepository.save(technician);

        leadService.create(
                new CurrentUser(data.user().getId(), data.company().getId(), data.user().getEmail(), data.user().getRole().name()),
                new LeadCreateRequest(
                        data.client().getId(),
                        null,
                        technician.getId(),
                        null,
                        "Assigned Customer",
                        "+15550001234",
                        "MacBook",
                        "Pro",
                        "Keyboard repair",
                        "Website",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );

        assertThat(telegramClient.chatIds()).containsExactly("444");
        assertThat(telegramClient.messages().getFirst())
                .contains("LeadFix Assignment")
                .contains("Assigned Customer")
                .contains("MacBook")
                .contains("Assigned: Assigned Tech <telegram-assigned-tech@example.com>")
                .contains("Problem:\nKeyboard repair");
        assertThat(telegramClient.buttons())
                .extracting(TelegramInlineButton::text)
                .containsExactly("Open Lead", "Open Repair Status");
    }

    @Test
    void leadAssignmentSendsToMultipleLinkedUsersAndOwnerFallback() {
        TestData data = createData();
        data.user().linkTelegram(301L, 311L, "ownerfallback", "Jane", "Owner", null);
        userRepository.save(data.user());
        User linkedTech = userRepository.save(new User(data.company(), "lead-linked-tech@example.com", "hash", "Lead Linked Tech", UserRole.TECHNICIAN));
        linkedTech.linkTelegram(302L, 322L, "leadlinked", "Lead", "Linked", null);
        userRepository.save(linkedTech);
        User unlinkedTech = userRepository.save(new User(data.company(), "lead-unlinked-tech@example.com", "hash", "Lead Unlinked Tech", UserRole.TECHNICIAN));

        leadService.create(
                new CurrentUser(data.user().getId(), data.company().getId(), data.user().getEmail(), data.user().getRole().name()),
                new LeadCreateRequest(
                        data.client().getId(),
                        null,
                        linkedTech.getId(),
                        List.of(linkedTech.getId(), unlinkedTech.getId()),
                        "Multi Assigned Customer",
                        "+15550005678",
                        "iPad",
                        "Air",
                        "Battery replacement",
                        "Walk-in",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );

        assertThat(telegramClient.chatIds()).containsExactly("322", "311");
        assertThat(telegramClient.messages().get(1))
                .contains("Telegram not linked for: Lead Unlinked Tech <lead-unlinked-tech@example.com>");
    }

    private Reminder createReminder(ReminderStatus status, Instant dueAt) {
        TestData data = createData();
        Reminder reminder = new Reminder(
                data.company(),
                data.lead(),
                data.client(),
                null,
                "Call customer",
                "Follow up about repair",
                dueAt,
                data.user()
        );
        reminder = reminderRepository.save(reminder);
        if (status != ReminderStatus.OPEN) {
            reminder.changeStatus(status);
            reminder = reminderRepository.save(reminder);
        }
        return reminder;
    }

    private TestData createData() {
        long id = COUNTER.incrementAndGet();
        Company company = companyRepository.save(new Company("FixPro " + id));
        User user = userRepository.save(new User(company, "owner-" + id + "@example.com", "hash", "Jane Owner", UserRole.OWNER));
        Client client = clientRepository.save(new Client(company, "Alice Customer", "+15550001001", null, "Referral", null));
        Lead lead = leadRepository.save(new Lead(
                company,
                client,
                null,
                null,
                "Alice Customer",
                "+15550001001",
                "iPhone 13",
                null,
                "Screen replacement",
                "Referral",
                null,
                null
        ));
        return new TestData(company, user, client, lead);
    }

    private record TestData(Company company, User user, Client client, Lead lead) {
    }

    @TestConfiguration
    static class TestConfig {

        @Bean
        @Primary
        FakeTelegramClient fakeTelegramClient() {
            return new FakeTelegramClient();
        }
    }

    static class FakeTelegramClient implements TelegramClient {
        private final List<String> messages = new ArrayList<>();
        private final List<String> chatIds = new ArrayList<>();
        private final List<TelegramInlineButton> buttons = new ArrayList<>();
        private String failureMessage;

        @Override
        public void sendMessage(String message) {
            sendMessage(message, List.of());
        }

        @Override
        public void sendMessage(String message, List<TelegramInlineButton> buttons) {
            sendMessage("test-chat", message, buttons);
        }

        @Override
        public void sendMessage(String chatId, String message, List<TelegramInlineButton> buttons) {
            if (failureMessage != null) {
                throw new TelegramNotificationException(failureMessage);
            }
            chatIds.add(chatId);
            messages.add(message);
            this.buttons.addAll(buttons);
        }

        void failWith(String message) {
            failureMessage = message;
        }

        List<String> messages() {
            return messages;
        }

        List<TelegramInlineButton> buttons() {
            return buttons;
        }

        List<String> chatIds() {
            return chatIds;
        }

        void reset() {
            messages.clear();
            chatIds.clear();
            buttons.clear();
            failureMessage = null;
        }
    }
}
