package com.leadfix.common.config;

import com.leadfix.activity.entity.Activity;
import com.leadfix.activity.entity.ActivityType;
import com.leadfix.activity.repository.ActivityRepository;
import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.entity.LeadStatus;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.note.entity.LeadNote;
import com.leadfix.note.repository.LeadNoteRepository;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.reminder.repository.ReminderRepository;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String DEMO_EMAIL = "demo@leadfix.local";

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final LeadRepository leadRepository;
    private final LeadNoteRepository leadNoteRepository;
    private final ReminderRepository reminderRepository;
    private final ActivityRepository activityRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(
            CompanyRepository companyRepository,
            UserRepository userRepository,
            ClientRepository clientRepository,
            LeadRepository leadRepository,
            LeadNoteRepository leadNoteRepository,
            ReminderRepository reminderRepository,
            ActivityRepository activityRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
        this.leadRepository = leadRepository;
        this.leadNoteRepository = leadNoteRepository;
        this.reminderRepository = reminderRepository;
        this.activityRepository = activityRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmailIgnoreCase(DEMO_EMAIL)) {
            log.info("Demo data already exists for {}", DEMO_EMAIL);
            return;
        }

        Company company = companyRepository.save(new Company("FixPro Service"));
        User owner = userRepository.save(new User(
                company,
                DEMO_EMAIL,
                passwordEncoder.encode("DemoPassword123"),
                "John Smith",
                UserRole.OWNER
        ));

        List<Client> clients = clientRepository.saveAll(List.of(
                new Client(company, "Alice Customer", "+15550001001", "alice@example.com", "Google", "Prefers text updates."),
                new Client(company, "Brian Carter", "+15550001002", "brian@example.com", "Walk-in", "Owns several Apple devices."),
                new Client(company, "Maya Patel", "+15550001003", "maya@example.com", "Referral", "Needs weekend pickup."),
                new Client(company, "Nina Brooks", "+15550001004", null, "Facebook", "Calls after 6 PM."),
                new Client(company, "Oscar Rivera", "+15550001005", "oscar@example.com", "Website", "Small business account.")
        ));

        Lead lead1 = lead(company, clients.get(0), owner, "Alice Customer", "+15550001001", "Phone", "iPhone 13", "Cracked screen and weak battery.", "Google", "189.00", null, LeadStatus.NEW);
        Lead lead2 = lead(company, clients.get(1), owner, "Brian Carter", "+15550001002", "Laptop", "MacBook Pro 14", "Keyboard has intermittent keys.", "Walk-in", "240.00", null, LeadStatus.IN_PROGRESS);
        Lead lead3 = lead(company, clients.get(2), owner, "Maya Patel", "+15550001003", "Tablet", "iPad Air", "Waiting for replacement charging port.", "Referral", "130.00", null, LeadStatus.WAITING_PARTS);
        Lead lead4 = lead(company, clients.get(3), owner, "Nina Brooks", "+15550001004", "Phone", "Samsung Galaxy S23", "Back glass replacement completed.", "Facebook", "155.00", null, LeadStatus.READY);
        Lead lead5 = lead(company, clients.get(4), owner, "Oscar Rivera", "+15550001005", "Console", "PlayStation 5", "HDMI port replacement completed.", "Website", "175.00", "175.00", LeadStatus.COMPLETED);
        Lead lead6 = lead(company, null, owner, "Chris Walk-in", "+15550001006", "Phone", "Pixel 8", "Water damage assessment cancelled by customer.", "Walk-in", "85.00", null, LeadStatus.CANCELLED);
        Lead lead7 = lead(company, clients.get(0), owner, "Alice Customer", "+15550001001", "Laptop", "Dell XPS 13", "Fan noise and overheating.", "Repeat customer", "120.00", null, LeadStatus.IN_PROGRESS);
        List<Lead> leads = leadRepository.saveAll(List.of(lead1, lead2, lead3, lead4, lead5, lead6, lead7));

        LeadNote note1 = leadNoteRepository.save(new LeadNote(company, leads.get(0), owner, "Customer approved screen replacement estimate."));
        LeadNote note2 = leadNoteRepository.save(new LeadNote(company, leads.get(1), owner, "Ordered keyboard assembly; expected arrival tomorrow."));
        LeadNote note3 = leadNoteRepository.save(new LeadNote(company, leads.get(4), owner, "Tested HDMI output twice before pickup."));
        LeadNote note4 = leadNoteRepository.save(new LeadNote(company, leads.get(6), owner, "Cleaned vents; waiting on thermal paste replacement."));

        Instant now = Instant.now();
        Reminder overdue = reminder(company, leads.get(1), clients.get(1), owner, "Call Brian with keyboard update", "Confirm parts ETA and pickup window.", now.minus(1, ChronoUnit.DAYS));
        Reminder today = reminder(company, leads.get(0), clients.get(0), owner, "Text Alice repair estimate", "Send quote and expected completion time.", now.plus(3, ChronoUnit.HOURS));
        Reminder tomorrow = reminder(company, leads.get(3), clients.get(3), owner, "Notify Nina phone is ready", null, now.plus(1, ChronoUnit.DAYS));
        Reminder completed = reminder(company, leads.get(4), clients.get(4), owner, "Confirm Oscar picked up PS5", "Ask for review after pickup.", now.minus(2, ChronoUnit.DAYS));
        completed.changeStatus(ReminderStatus.COMPLETED);
        Reminder clientFollowUp = reminder(company, null, clients.get(2), owner, "Follow up with Maya", "Let her know the charging port arrived.", now.plus(2, ChronoUnit.DAYS));
        List<Reminder> reminders = reminderRepository.saveAll(List.of(overdue, today, tomorrow, completed, clientFollowUp));

        activityRepository.saveAll(List.of(
                activity(company, null, clients.get(0), owner, ActivityType.CLIENT_CREATED, "Client created", clientMetadata(clients.get(0))),
                activity(company, null, clients.get(1), owner, ActivityType.CLIENT_CREATED, "Client created", clientMetadata(clients.get(1))),
                activity(company, leads.get(0), clients.get(0), owner, ActivityType.LEAD_CREATED, "Lead created", leadMetadata(leads.get(0))),
                activity(company, leads.get(1), clients.get(1), owner, ActivityType.LEAD_CREATED, "Lead created", leadMetadata(leads.get(1))),
                activity(company, leads.get(1), clients.get(1), owner, ActivityType.LEAD_STATUS_CHANGED, "Lead status changed", statusMetadata(leads.get(1), "NEW", "IN_PROGRESS")),
                activity(company, leads.get(4), clients.get(4), owner, ActivityType.LEAD_STATUS_CHANGED, "Lead status changed", statusMetadata(leads.get(4), "READY", "COMPLETED")),
                activity(company, leads.get(0), clients.get(0), owner, ActivityType.NOTE_CREATED, "Note created", noteMetadata(note1)),
                activity(company, leads.get(1), clients.get(1), owner, ActivityType.NOTE_CREATED, "Note created", noteMetadata(note2)),
                activity(company, leads.get(4), clients.get(4), owner, ActivityType.NOTE_CREATED, "Note created", noteMetadata(note3)),
                activity(company, leads.get(6), clients.get(0), owner, ActivityType.NOTE_CREATED, "Note created", noteMetadata(note4)),
                activity(company, reminders.get(0).getLead(), reminders.get(0).getClient(), owner, ActivityType.REMINDER_CREATED, "Reminder created", reminderMetadata(reminders.get(0))),
                activity(company, reminders.get(1).getLead(), reminders.get(1).getClient(), owner, ActivityType.REMINDER_CREATED, "Reminder created", reminderMetadata(reminders.get(1))),
                activity(company, reminders.get(3).getLead(), reminders.get(3).getClient(), owner, ActivityType.REMINDER_COMPLETED, "Reminder completed", reminderMetadata(reminders.get(3)))
        ));

        log.info("Seeded LeadFix demo data for {}", DEMO_EMAIL);
    }

    private Lead lead(
            Company company,
            Client client,
            User owner,
            String customerName,
            String customerPhone,
            String deviceType,
            String deviceModel,
            String problemDescription,
            String source,
            String estimatedPrice,
            String finalPrice,
            LeadStatus status
    ) {
        Lead lead = new Lead(
                company,
                client,
                null,
                owner,
                customerName,
                customerPhone,
                deviceType,
                deviceModel,
                problemDescription,
                source,
                money(estimatedPrice),
                money(finalPrice)
        );
        lead.changeStatus(status);
        return lead;
    }

    private Reminder reminder(Company company, Lead lead, Client client, User owner, String title, String description, Instant dueAt) {
        return new Reminder(company, lead, client, owner, title, description, dueAt, owner);
    }

    private Activity activity(Company company, Lead lead, Client client, User actor, ActivityType type, String message, String metadataJson) {
        return new Activity(company, lead, client, actor, type, message, metadataJson);
    }

    private BigDecimal money(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private String leadMetadata(Lead lead) {
        return metadata(
                "leadId", lead.getId(),
                "clientId", lead.getClient() == null ? null : lead.getClient().getId(),
                "customerName", lead.getCustomerName(),
                "customerPhone", lead.getCustomerPhone(),
                "deviceType", lead.getDeviceType()
        );
    }

    private String statusMetadata(Lead lead, String oldStatus, String newStatus) {
        return metadata(
                "leadId", lead.getId(),
                "customerName", lead.getCustomerName(),
                "customerPhone", lead.getCustomerPhone(),
                "deviceType", lead.getDeviceType(),
                "oldStatus", oldStatus,
                "newStatus", newStatus
        );
    }

    private String clientMetadata(Client client) {
        return metadata("clientId", client.getId(), "fullName", client.getFullName(), "phone", client.getPhone());
    }

    private String noteMetadata(LeadNote note) {
        return metadata("noteId", note.getId());
    }

    private String reminderMetadata(Reminder reminder) {
        return metadata(
                "reminderId", reminder.getId(),
                "leadId", reminder.getLead() == null ? null : reminder.getLead().getId(),
                "clientId", reminder.getClient() == null ? null : reminder.getClient().getId(),
                "title", reminder.getTitle(),
                "dueAt", reminder.getDueAt()
        );
    }

    private String metadata(Object... values) {
        StringBuilder builder = new StringBuilder("{");
        for (int i = 0; i < values.length; i += 2) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append('"').append(values[i]).append('"').append(':');
            Object value = values[i + 1];
            if (value == null) {
                builder.append("null");
            } else {
                builder.append('"').append(escape(String.valueOf(value))).append('"');
            }
        }
        return builder.append('}').toString();
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
