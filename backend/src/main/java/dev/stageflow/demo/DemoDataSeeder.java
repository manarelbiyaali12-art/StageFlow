package dev.stageflow.demo;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

import dev.stageflow.admin.AuditService;
import dev.stageflow.admin.Report;
import dev.stageflow.admin.ReportRepository;
import dev.stageflow.application.*;
import dev.stageflow.application.ApplicationStatus.Actor;
import dev.stageflow.catalog.*;
import dev.stageflow.company.*;
import dev.stageflow.favorite.Favorite;
import dev.stageflow.favorite.FavoriteRepository;
import dev.stageflow.interview.*;
import dev.stageflow.internship.*;
import dev.stageflow.matching.MatchingEngine;
import dev.stageflow.messaging.*;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import dev.stageflow.student.*;
import dev.stageflow.user.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reproducible DEMO dataset. Runs only when stageflow.demo.enabled=true AND the database has no users.
 * Every company, person and resume here is FICTIONAL (emails use the reserved demo.stageflow.dev domain)
 * and the UI shows a "Demo data" banner when this mode is on.
 */
@Component
@ConditionalOnProperty(name = "stageflow.demo.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    public static final String DEMO_PASSWORD = "StageFlow2026";

    private final UserRepository users;
    private final CompanyRepository companies;
    private final CompanyMemberRepository members;
    private final StudentProfileRepository profiles;
    private final ResumeRepository resumes;
    private final SkillRepository skills;
    private final CategoryRepository categories;
    private final InternshipOfferRepository offers;
    private final ApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final ApplicationNoteRepository notes;
    private final InterviewRepository interviews;
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final FavoriteRepository favorites;
    private final ReportRepository reports;
    private final NotificationService notifications;
    private final AuditService audit;
    private final FileStorageService storage;
    private final MatchingEngine matching;
    private final ResumeTextExtractor extractor;
    private final PasswordEncoder encoder;
    private final Random random = new Random(42); // fixed seed -> reproducible dataset

    private Map<String, Skill> skillByName;
    private Map<String, Category> categoryByName;
    private String passwordHash;

    public DemoDataSeeder(UserRepository users, CompanyRepository companies, CompanyMemberRepository members,
                          StudentProfileRepository profiles, ResumeRepository resumes, SkillRepository skills,
                          CategoryRepository categories, InternshipOfferRepository offers, ApplicationRepository applications,
                          ApplicationStatusHistoryRepository history, ApplicationNoteRepository notes, InterviewRepository interviews,
                          ConversationRepository conversations, MessageRepository messages, FavoriteRepository favorites,
                          ReportRepository reports, NotificationService notifications, AuditService audit,
                          FileStorageService storage, MatchingEngine matching, PasswordEncoder encoder,
                          ResumeTextExtractor extractor) {
        this.extractor = extractor;
        this.users = users;
        this.companies = companies;
        this.members = members;
        this.profiles = profiles;
        this.resumes = resumes;
        this.skills = skills;
        this.categories = categories;
        this.offers = offers;
        this.applications = applications;
        this.history = history;
        this.notes = notes;
        this.interviews = interviews;
        this.conversations = conversations;
        this.messages = messages;
        this.favorites = favorites;
        this.reports = reports;
        this.notifications = notifications;
        this.audit = audit;
        this.storage = storage;
        this.matching = matching;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            log.info("Demo seed skipped: database already contains users.");
            return;
        }
        log.info("Seeding FICTIONAL demo data...");
        passwordHash = encoder.encode(DEMO_PASSWORD);
        skillByName = new HashMap<>();
        skills.findAll().forEach(s -> skillByName.put(s.getName(), s));
        categoryByName = new HashMap<>();
        categories.findAll().forEach(c -> categoryByName.put(c.getName(), c));

        User admin = user("admin@demo.stageflow.dev", "Nadia Admin", Role.ADMIN);

        // ------------------------------- companies -------------------------------
        Company nordwave = company("Nordwave Analytics", "Data & AI consulting", "51-200", "Casablanca", "#2563EB",
                "We turn messy data into decisions.", true);
        Company atlas = company("Atlas Fintech", "Financial technology", "201-1000", "Rabat", "#0F8F7E",
                "Payments infrastructure for North Africa.", true);
        Company medina = company("Medina Digital Studio", "Product design & web agency", "11-50", "Marrakech", "#C2410C",
                "Crafting delightful digital products.", true);
        Company sahara = company("Sahara Robotics", "Embedded systems & IoT", "11-50", "Tangier", "#7C3AED",
                "Smart sensors for agriculture.", false);

        User yasmine = recruiter("yasmine.recruiter@demo.stageflow.dev", "Yasmine El Idrissi", nordwave, CompanyMember.MemberRole.OWNER, "Head of Talent");
        User karim = recruiter("karim.recruiter@demo.stageflow.dev", "Karim Benali", nordwave, CompanyMember.MemberRole.MEMBER, "Data Team Lead");
        User sofia = recruiter("sofia.recruiter@demo.stageflow.dev", "Sofia Haddad", atlas, CompanyMember.MemberRole.OWNER, "Engineering Manager");
        User omar = recruiter("omar.recruiter@demo.stageflow.dev", "Omar Tazi", medina, CompanyMember.MemberRole.OWNER, "Design Director");
        User lina = recruiter("lina.recruiter@demo.stageflow.dev", "Lina Chraibi", sahara, CompanyMember.MemberRole.OWNER, "CTO");

        // -------------------------------- offers --------------------------------
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<InternshipOffer> o = new ArrayList<>();
        o.add(offer(nordwave, yasmine, "Data Science & AI", "Machine Learning Engineer Intern (PFE)",
                "Build and evaluate NLP models that classify customer feedback for our retail clients.",
                "Casablanca", WorkMode.HYBRID, InternshipType.PFE, RequiredLevel.BAC_5, 6, 4000, today.plusDays(25), 3,
                req("Python", "Machine Learning", "NLP", "SQL"), nice("PyTorch", "Docker"), 40, 310));
        o.add(offer(nordwave, karim, "Data Science & AI", "Data Analyst Intern",
                "Design dashboards and automate KPI reporting with our analytics team.",
                "Casablanca", WorkMode.ONSITE, InternshipType.PFA, RequiredLevel.BAC_3, 2, 2500, today.plusDays(12), 2,
                req("SQL", "Power BI", "Data Analysis"), nice("Python", "Excel"), 25, 190));
        o.add(offer(nordwave, yasmine, "Cloud & DevOps", "MLOps Intern — Model Deployment",
                "Industrialize model training and serving pipelines with containers and CI/CD.",
                "Remote", WorkMode.REMOTE, InternshipType.PFE, RequiredLevel.BAC_5, 6, 4500, today.plusDays(40), 1,
                req("Docker", "Python", "CI/CD"), nice("Kubernetes", "AWS"), 9, 120));
        o.add(offer(atlas, sofia, "Software Engineering", "Full Stack Engineer Intern (Angular / Spring Boot)",
                "Join the merchant dashboard squad and ship features end-to-end, from Angular UI to Spring Boot APIs.",
                "Rabat", WorkMode.HYBRID, InternshipType.PFE, RequiredLevel.BAC_5, 6, 5000, today.plusDays(30), 2,
                req("Angular", "TypeScript", "Java", "Spring Boot"), nice("MySQL", "Docker", "Git"), 33, 420));
        o.add(offer(atlas, sofia, "Software Engineering", "Backend Java Intern — Payments API",
                "Help design idempotent, well-tested payment endpoints.",
                "Rabat", WorkMode.ONSITE, InternshipType.PFA, RequiredLevel.BAC_4, 3, 3000, today.plusDays(18), 2,
                req("Java", "Spring Boot", "REST APIs", "SQL"), nice("Microservices"), 20, 260));
        o.add(offer(atlas, sofia, "Cybersecurity", "Application Security Intern",
                "Run threat modeling sessions and automate security checks in our pipelines.",
                "Rabat", WorkMode.HYBRID, InternshipType.PFE, RequiredLevel.BAC_5, 6, 4500, today.plusDays(35), 1,
                req("OWASP", "Network Security", "Linux"), nice("Penetration Testing", "Python"), 14, 150));
        o.add(offer(atlas, sofia, "Web Development", "Frontend Intern — Design System",
                "Contribute accessible components to our Angular design system.",
                "Remote", WorkMode.REMOTE, InternshipType.PFA, RequiredLevel.BAC_3, 3, 2500, today.plusDays(9), 1,
                req("Angular", "SCSS", "TypeScript"), nice("Figma", "Design Systems"), 6, 98));
        o.add(offer(medina, omar, "UI/UX Design", "Product Designer Intern",
                "Research, prototype and test new flows for a hospitality booking app.",
                "Marrakech", WorkMode.ONSITE, InternshipType.PFE, RequiredLevel.BAC_4, 4, 3000, today.plusDays(21), 1,
                req("Figma", "UX Research", "Prototyping"), nice("UI Design", "Design Systems"), 18, 205));
        o.add(offer(medina, omar, "Web Development", "Web Developer Intern (React / Node.js)",
                "Build marketing sites and small web apps for our clients.",
                "Marrakech", WorkMode.HYBRID, InternshipType.INITIATION, RequiredLevel.BAC_2, 2, 1500, today.plusDays(15), 2,
                req("JavaScript", "React", "HTML", "CSS"), nice("Node.js"), 11, 140));
        o.add(offer(medina, omar, "Mobile Development", "Flutter Mobile Intern",
                "Ship a cross-platform app for a local restaurant network.",
                "Marrakech", WorkMode.REMOTE, InternshipType.SUMMER, RequiredLevel.BAC_3, 2, 2000, today.plusDays(28), 1,
                req("Flutter"), nice("Android", "Git"), 4, 75));
        o.add(offer(sahara, lina, "Embedded Systems", "Embedded C / IoT Intern",
                "Develop firmware for low-power soil sensors.",
                "Tangier", WorkMode.ONSITE, InternshipType.PFE, RequiredLevel.BAC_5, 6, 3500, today.plusDays(45), 2,
                req("Embedded C", "IoT", "C"), nice("Linux", "Python"), 7, 66));
        o.add(offer(sahara, lina, "Data Science & AI", "Computer Vision Intern — Crop Monitoring",
                "Train detection models on drone imagery.",
                "Tangier", WorkMode.HYBRID, InternshipType.PFE, RequiredLevel.BAC_5, 6, 3500, today.plusDays(50), 1,
                req("Python", "Computer Vision", "PyTorch"), nice("Docker"), 3, 58));
        o.add(offer(nordwave, karim, "Business & Marketing", "Growth Marketing Intern",
                "Plan campaigns and measure their impact with data.",
                "Casablanca", WorkMode.HYBRID, InternshipType.INITIATION, RequiredLevel.ANY, 2, null, today.plusDays(20), 1,
                req("Digital Marketing", "Data Analysis"), nice("English"), 2, 44));
        // Non-public lifecycle states (visible only in the recruiter/admin spaces)
        InternshipOffer draft = offer(atlas, sofia, "Cloud & DevOps", "Platform Engineering Intern (archived)",
                "Kubernetes platform work for our internal developer portal.",
                "Rabat", WorkMode.HYBRID, InternshipType.PFE, RequiredLevel.BAC_5, 6, 5000, today.plusDays(60), 1,
                req("Kubernetes", "Docker", "Terraform"), nice("Go"), 0, 0);
        draft.transitionTo(OfferStatus.CLOSED, today);
        draft.transitionTo(OfferStatus.ARCHIVED, today);
        InternshipOffer paused = offer(medina, omar, "UI/UX Design", "Motion Design Intern",
                "Animations for brand campaigns.", "Marrakech", WorkMode.ONSITE, InternshipType.SUMMER, RequiredLevel.ANY, 2, 1500,
                today.plusDays(30), 1, req("UI Design"), nice("Prototyping"), 7, 30);
        paused.transitionTo(OfferStatus.PAUSED, today);
        InternshipOffer closed = offer(nordwave, yasmine, "Data Science & AI", "BI Developer Intern (filled)",
                "Data warehouse modelling.", "Casablanca", WorkMode.ONSITE, InternshipType.PFA, RequiredLevel.BAC_4, 3, 3000,
                today.plusDays(5), 1, req("SQL", "Power BI"), nice("Spark"), 60, 380);
        closed.transitionTo(OfferStatus.CLOSED, today);
        InternshipOffer newDraft = new InternshipOffer(sahara, lina);
        newDraft.setTitle("Robotics Software Intern");
        newDraft.setSummary("ROS-based navigation for field robots.");
        newDraft.setDescription("Work with our robotics team on autonomous navigation. (Draft not yet published.)");
        newDraft.setCity("Tangier");
        newDraft.setWorkMode(WorkMode.ONSITE);
        newDraft.setType(InternshipType.PFE);
        newDraft.setLevel(RequiredLevel.BAC_5);
        newDraft.setDurationMonths(6);
        newDraft.setDeadline(today.plusDays(70));
        newDraft.setCategory(categoryByName.get("Embedded Systems"));
        offers.save(newDraft);

        // ------------------------------- students -------------------------------
        StudentProfile amina = student("amina.student@demo.stageflow.dev", "Amina Berrada", "Software engineering & AI student — building full stack apps",
                "ENSIAS (fictional record)", "Engineering degree — Software Engineering & AI", StudyLevel.BAC_5, "Software Engineering", "Rabat",
                "Rabat,Casablanca", "HYBRID", "PFE", skills("Angular", 4, "TypeScript", 4, "Java", 4, "Spring Boot", 3, "MySQL", 3, "Git", 4,
                        "Python", 3, "Docker", 2, "English", 4, "Teamwork", 4));
        StudentProfile youssef = student("youssef.student@demo.stageflow.dev", "Youssef Amrani", "Data science student passionate about NLP",
                "INPT (fictional record)", "Engineering degree — Data Science", StudyLevel.BAC_5, "Data Science & AI", "Casablanca",
                "Casablanca", "ANY", "PFE", skills("Python", 5, "Machine Learning", 4, "NLP", 4, "SQL", 3, "Pandas", 4, "PyTorch", 3, "Statistics", 4));
        StudentProfile salma = student("salma.student@demo.stageflow.dev", "Salma Ouazzani", "4th-year computer science student",
                "FST (fictional record)", "Master — Computer Science", StudyLevel.BAC_4, "Software Engineering", "Rabat",
                "Rabat", "ONSITE", "PFA", skills("Java", 4, "Spring Boot", 3, "REST APIs", 3, "SQL", 4, "Git", 3, "Linux", 2));
        StudentProfile hamza = student("hamza.student@demo.stageflow.dev", "Hamza Lahlou", "UX designer who loves user research",
                "ESAV (fictional record)", "Bachelor — Interaction Design", StudyLevel.BAC_3, "UI/UX Design", "Marrakech",
                "Marrakech", "ONSITE", "ANY", skills("Figma", 5, "UX Research", 4, "Prototyping", 4, "UI Design", 4, "HTML", 2, "CSS", 2));
        StudentProfile imane = student("imane.student@demo.stageflow.dev", "Imane Kettani", "Security enthusiast — CTF player",
                "ENSA (fictional record)", "Engineering degree — Cybersecurity", StudyLevel.BAC_5, "Cybersecurity", "Rabat",
                "Rabat", "HYBRID", "PFE", skills("Network Security", 4, "Linux", 4, "OWASP", 3, "Python", 3, "Penetration Testing", 3));
        StudentProfile mehdi = student("mehdi.student@demo.stageflow.dev", "Mehdi Fassi", "Frontend developer in training",
                "EMSI (fictional record)", "Bachelor — Web Development", StudyLevel.BAC_3, "Web Development", "Casablanca",
                "Casablanca,Remote", "REMOTE", "PFA", skills("Angular", 3, "TypeScript", 3, "HTML", 4, "CSS", 4, "SCSS", 3, "JavaScript", 4));
        StudentProfile rania = student("rania.student@demo.stageflow.dev", "Rania Bouzid", "Embedded systems student",
                "ENSET (fictional record)", "Engineering degree — Embedded Systems", StudyLevel.BAC_5, "Embedded Systems", "Tangier",
                "Tangier", "ONSITE", "PFE", skills("Embedded C", 4, "C", 4, "IoT", 3, "Linux", 3, "Python", 2));
        StudentProfile adam = student("adam.student@demo.stageflow.dev", "Adam Naciri", "First-year student exploring web dev",
                "OFPPT (fictional record)", "DTS — Digital Development", StudyLevel.BAC_2, "Web Development", "Marrakech",
                "Marrakech", "ANY", "INITIATION", skills("HTML", 3, "CSS", 3, "JavaScript", 2, "React", 1));

        // ----------------------------- applications -----------------------------
        Instant now = Instant.now();
        InternshipOffer ml = o.get(0), analyst = o.get(1), mlops = o.get(2), fullstack = o.get(3), backend = o.get(4),
                appsec = o.get(5), frontend = o.get(6), designer = o.get(7), webdev = o.get(8), iot = o.get(10), cv = o.get(11);

        Application a1 = apply(amina, fullstack, now.minus(20, ChronoUnit.DAYS), "I build Angular + Spring Boot apps and would love to join your squad.");
        move(a1, sofia, ApplicationStatus.UNDER_REVIEW, 19, null);
        move(a1, sofia, ApplicationStatus.SHORTLISTED, 16, "Strong portfolio, great Angular skills");
        Interview i1 = interview(a1, sofia, now.plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS).plus(9, ChronoUnit.HOURS), InterviewMode.ONLINE,
                null, "https://meet.example.com/stageflow-demo-1", "Technical interview (45 min): Angular + REST API design.");
        move(a1, sofia, ApplicationStatus.INTERVIEW_SCHEDULED, 14, "Interview proposed");
        i1.setStatus(InterviewStatus.CONFIRMED);
        conversation(a1, List.of(
                new Object[]{sofia, "Hi Amina, thanks for your application! We'd like to schedule a technical interview.", 15},
                new Object[]{amina.getUser(), "Thank you! I'm available any afternoon next week.", 15},
                new Object[]{sofia, "Perfect — I've sent an invitation. Looking forward to it.", 14}));
        notes.save(new ApplicationNote(a1, sofia, "Very clean GitHub. Ask about state management choices."));

        Application a2 = apply(amina, backend, now.minus(12, ChronoUnit.DAYS), null);
        move(a2, sofia, ApplicationStatus.UNDER_REVIEW, 10, null);
        Application a3 = apply(amina, frontend, now.minus(5, ChronoUnit.DAYS), "Design systems are my favourite topic.");
        Application a4 = apply(amina, mlops, now.minus(30, ChronoUnit.DAYS), null);
        move(a4, yasmine, ApplicationStatus.REJECTED, 25, "Looking for more MLOps experience this time.");

        Application b1 = apply(youssef, ml, now.minus(18, ChronoUnit.DAYS), "NLP is exactly what I work on in my final-year project.");
        move(b1, yasmine, ApplicationStatus.UNDER_REVIEW, 17, null);
        move(b1, karim, ApplicationStatus.SHORTLISTED, 15, null);
        Interview i2 = interview(b1, karim, now.minus(8, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS).plus(10, ChronoUnit.HOURS), InterviewMode.ONSITE, "Nordwave HQ, Casablanca (fictional)", null, "Bring a notebook of a past project.");
        move(b1, karim, ApplicationStatus.INTERVIEW_SCHEDULED, 12, "Interview proposed");
        i2.setStatus(InterviewStatus.COMPLETED);
        move(b1, yasmine, ApplicationStatus.ACCEPTED, 4, "Welcome aboard!");
        Application b2 = apply(youssef, analyst, now.minus(9, ChronoUnit.DAYS), null);
        move(b2, karim, ApplicationStatus.SHORTLISTED, 6, null);
        Application b3 = apply(youssef, cv, now.minus(3, ChronoUnit.DAYS), null);

        Application c1 = apply(salma, backend, now.minus(14, ChronoUnit.DAYS), "Java and Spring Boot are my core skills.");
        move(c1, sofia, ApplicationStatus.SHORTLISTED, 11, null);
        Interview i3 = interview(c1, sofia, now.plus(6, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS).plus(13, ChronoUnit.HOURS).plus(30, ChronoUnit.MINUTES), InterviewMode.ONSITE,
                "Atlas Fintech office, Rabat (fictional)", null, "Pair-programming exercise.");
        move(c1, sofia, ApplicationStatus.INTERVIEW_SCHEDULED, 9, "Interview proposed");
        Application c2 = apply(salma, fullstack, now.minus(7, ChronoUnit.DAYS), null);
        move(c2, sofia, ApplicationStatus.UNDER_REVIEW, 5, null);

        Application d1 = apply(hamza, designer, now.minus(11, ChronoUnit.DAYS), "Attached my portfolio with three case studies.");
        move(d1, omar, ApplicationStatus.SHORTLISTED, 8, null);
        Application d2 = apply(hamza, webdev, now.minus(6, ChronoUnit.DAYS), null);
        move(d2, omar, ApplicationStatus.REJECTED, 3, "Role needs more coding experience.");

        Application e1 = apply(imane, appsec, now.minus(10, ChronoUnit.DAYS), "Top 10 national CTF ranking (fictional).");
        move(e1, sofia, ApplicationStatus.UNDER_REVIEW, 8, null);
        Application e2 = apply(imane, fullstack, now.minus(4, ChronoUnit.DAYS), null);
        move(e2, sofia, ApplicationStatus.WITHDRAWN, 2, "Accepted another offer.");

        Application f1 = apply(mehdi, frontend, now.minus(8, ChronoUnit.DAYS), null);
        move(f1, sofia, ApplicationStatus.SHORTLISTED, 6, null);
        Application f2 = apply(mehdi, fullstack, now.minus(2, ChronoUnit.DAYS), null);

        Application g1 = apply(rania, iot, now.minus(16, ChronoUnit.DAYS), "Firmware is my thing.");
        move(g1, lina, ApplicationStatus.UNDER_REVIEW, 13, null);
        Application h1 = apply(adam, webdev, now.minus(1, ChronoUnit.DAYS), "Eager to learn!");

        // ---------------------------- favorites & misc ---------------------------
        favorites.save(new Favorite(amina, ml));
        favorites.save(new Favorite(amina, appsec));
        favorites.save(new Favorite(amina, frontend));
        favorites.save(new Favorite(mehdi, fullstack));
        favorites.save(new Favorite(youssef, mlops));
        reports.save(new Report(adam.getUser(), o.get(12), Report.Reason.MISLEADING, "Stipend information is missing (demo report)."));

        notifications.notify(amina.getUser(), NotificationType.INTERVIEW_SCHEDULED, "Interview invitation: " + fullstack.getTitle(),
                "Atlas Fintech invited you to an interview.", "/student/interviews");
        notifications.notify(amina.getUser(), NotificationType.APPLICATION_STATUS_CHANGED, "Good news!",
                "You've been shortlisted for " + fullstack.getTitle() + ".", "/student/applications/" + a1.getId());
        notifications.notify(youssef.getUser(), NotificationType.APPLICATION_STATUS_CHANGED, "Congratulations!",
                "Your application for " + ml.getTitle() + " has been accepted.", "/student/applications/" + b1.getId());
        notifications.notify(sofia, NotificationType.APPLICATION_RECEIVED, "New application for " + fullstack.getTitle(),
                mehdi.getUser().getFullName() + " applied.", "/recruiter/offers/" + fullstack.getId() + "/pipeline");
        notifications.notify(admin, NotificationType.ACCOUNT, "Company awaiting verification",
                sahara.getName() + " registered and awaits verification.", "/admin/companies");

        audit.log(admin.getId(), "DEMO_SEEDED", "SYSTEM", null, "Fictional demo dataset created");
        log.info("Fictional demo data ready (local testing only).");
        Objects.requireNonNull(List.of(a2, a3, b2, b3, c2, d2, e1, f1, f2, g1, h1, i3));
    }

    // ------------------------------------------------------------------ helpers

    private User user(String email, String name, Role role) {
        User u = new User(email, passwordHash, name, role);
        u.markEmailVerified(); // demo accounts are usable immediately
        return users.save(u);
    }

    private Company company(String name, String sector, String size, String city, String color, String tagline, boolean verified) {
        Company c = new Company(name, dev.stageflow.shared.util.Slugs.slugify(name));
        c.setSector(sector);
        c.setSizeRange(size);
        c.setCity(city);
        c.setBrandColor(color);
        c.setTagline(tagline);
        c.setWebsite("https://example.com");
        c.setDescription(name + " is a FICTIONAL company created for the StageFlow demo. " + tagline
                + " Our interns work on real projects with a dedicated mentor, weekly feedback and a clear learning plan.");
        c.setCulture("Small autonomous squads, written decisions, and a no-blame culture. Mentorship is part of everyone's job.");
        c.setBenefits("Monthly stipend\nMentorship program\nFlexible hours\nTransport allowance\nPossibility of hiring after the internship");
        if (verified) c.verify();
        return companies.save(c);
    }

    private User recruiter(String email, String name, Company c, CompanyMember.MemberRole role, String title) {
        User u = user(email, name, Role.RECRUITER);
        members.save(new CompanyMember(c, u, role, title));
        return u;
    }

    private record SkillReq(String name, boolean required) { }

    private List<SkillReq> req(String... names) { return Arrays.stream(names).map(n -> new SkillReq(n, true)).toList(); }

    private List<SkillReq> nice(String... names) { return Arrays.stream(names).map(n -> new SkillReq(n, false)).toList(); }

    private InternshipOffer offer(Company c, User by, String category, String title, String summary, String city, WorkMode mode,
                                  InternshipType type, RequiredLevel level, int months, Integer stipend, LocalDate deadline,
                                  int positions, List<SkillReq> required, List<SkillReq> niceToHave, int publishedDaysAgo, int views) {
        InternshipOffer o = new InternshipOffer(c, by);
        o.setTitle(title);
        o.setSummary(summary);
        o.setDescription(summary + "\n\nYou will join a team that ships to production every week. We value curiosity, clear "
                + "communication and clean code. This offer is part of the FICTIONAL StageFlow demo dataset.");
        o.setMissions("Understand the business need with your mentor\nDesign and implement the solution iteratively\n"
                + "Write tests and documentation\nPresent your results to the team");
        o.setRequirements("Currently enrolled in a relevant program\nAble to work in a team\nGood written English or French");
        o.setCity(city);
        o.setWorkMode(mode);
        o.setType(type);
        o.setLevel(level);
        o.setDurationMonths(months);
        o.setStipendMad(stipend);
        o.setPositions(positions);
        o.setDeadline(deadline);
        o.setStartDate(deadline.plusDays(20));
        o.setCategory(categoryByName.get(category));
        List<OfferSkill> list = new ArrayList<>();
        for (SkillReq r : concat(required, niceToHave)) {
            Skill s = Objects.requireNonNull(skillByName.get(r.name()), "Unknown demo skill " + r.name());
            list.add(new OfferSkill(o, s, r.required()));
        }
        o.replaceSkills(list);
        o.transitionTo(OfferStatus.PUBLISHED, LocalDate.now(ZoneOffset.UTC));
        o.seedStats(Instant.now().minus(publishedDaysAgo, ChronoUnit.DAYS), views);
        return offers.save(o);
    }

    private static <T> List<T> concat(List<T> a, List<T> b) {
        List<T> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    private Map<String, Integer> skills(Object... pairs) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], (Integer) pairs[i + 1]);
        return m;
    }

    private StudentProfile student(String email, String name, String headline, String university, String degree, StudyLevel level,
                                   String domain, String city, String cities, String workMode, String type, Map<String, Integer> skillLevels) {
        User u = user(email, name, Role.STUDENT);
        StudentProfile p = new StudentProfile(u);
        p.setHeadline(headline);
        p.setBio("Fictional demo profile. " + headline + ". I enjoy learning by building real projects and working in teams.");
        p.setUniversity(university);
        p.setDegree(degree);
        p.setStudyLevel(level);
        p.setDomain(categoryByName.get(domain));
        p.setCity(city);
        p.setPreferredCities(cities);
        p.setPreferredWorkMode(workMode);
        p.setPreferredType(type);
        p.setAvailableFrom(LocalDate.now(ZoneOffset.UTC).plusDays(random.nextInt(30)));
        p.setLanguages("Arabic, French, English");
        p.setGithubUrl("https://github.com/");
        p.setLinkedinUrl("https://www.linkedin.com/");
        skillLevels.forEach((n, l) -> p.getSkills().add(new StudentSkill(p, Objects.requireNonNull(skillByName.get(n), n), l)));
        profiles.save(p);
        byte[] pdf = demoPdf(name, headline, university, degree, city, skillLevels.keySet());
        String key = storage.storeBytes(pdf);
        Resume resume = new Resume(p, "Main resume", name.toLowerCase().replace(' ', '-') + "-cv-demo.pdf", key, pdf.length);
        resume.setExtraction(extractor.extract(pdf)); // the real extraction path, on the generated PDF
        resumes.save(resume);
        return p;
    }

    private Application apply(StudentProfile p, InternshipOffer o, Instant at, String letter) {
        Resume r = resumes.findByProfileIdOrderByUploadedAtDesc(p.getId()).getFirst();
        int score = matching.match(p, o, LocalDate.now(ZoneOffset.UTC)).score();
        Application a = new Application(o, p, letter, r.getOriginalFilename(), storage.copy(r.getStorageKey()), score);
        a.backdate(at);
        applications.save(a);
        history.save(new ApplicationStatusHistory(a, null, ApplicationStatus.SUBMITTED, p.getUser(), null, at));
        return a;
    }

    private void move(Application a, User by, ApplicationStatus target, int daysAgo, String note) {
        Instant at = Instant.now().minus(daysAgo, ChronoUnit.DAYS).plus(random.nextInt(8), ChronoUnit.HOURS);
        boolean byStudent = target == ApplicationStatus.WITHDRAWN;
        ApplicationStatus from = a.transitionTo(target, byStudent ? Actor.STUDENT : Actor.SYSTEM);
        a.touch(at);
        history.save(new ApplicationStatusHistory(a, from, target, byStudent ? a.getStudent().getUser() : by, note, at));
    }

    private Interview interview(Application a, User by, Instant when, InterviewMode mode, String location, String url, String instructions) {
        Interview i = new Interview(a, by);
        i.setScheduledAt(when);
        i.setDurationMinutes(45);
        i.setMode(mode);
        i.setLocation(location);
        i.setMeetingUrl(url);
        i.setInstructions(instructions);
        return interviews.save(i);
    }

    private void conversation(Application a, List<Object[]> msgs) {
        Conversation c = conversations.save(new Conversation(a));
        for (Object[] m : msgs) {
            Message saved = messages.save(new Message(c, (User) m[0], (String) m[1]));
            c.setLastMessageAt(saved.getSentAt());
        }
        c.setStudentLastReadAt(Instant.now());
    }

    /**
     * A clearly FICTIONAL one-page CV generated with PDFBox from the demo profile (no real CV is ever used).
     * It gives Smart Match 2.0 real PDF text to extract in demo mode.
     */
    static byte[] demoPdf(String name, String headline, String university, String degree, String city, Collection<String> skills) {
        List<String> skillList = new ArrayList<>(skills);
        List<String> lines = new ArrayList<>(List.of(
                "FICTIONAL DEMO RESUME - generated by StageFlow, not a real person",
                name,
                headline + " - " + city,
                "",
                "Education",
                degree + ", " + university,
                "",
                "Technical skills",
                String.join(", ", skillList),
                "",
                "Projects"));
        for (int i = 0; i + 1 < skillList.size() && i < 4; i += 2) {
            lines.add("- Built a team project with " + skillList.get(i) + " and " + skillList.get(i + 1)
                    + ": requirements, implementation, tests and a short demo.");
        }
        lines.addAll(List.of("", "Interests", "Open source, hackathons, technical writing"));
        try (org.apache.pdfbox.pdmodel.PDDocument doc = new org.apache.pdfbox.pdmodel.PDDocument();
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            org.apache.pdfbox.pdmodel.PDPage page = new org.apache.pdfbox.pdmodel.PDPage(org.apache.pdfbox.pdmodel.common.PDRectangle.A4);
            doc.addPage(page);
            var font = new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA);
            try (var cs = new org.apache.pdfbox.pdmodel.PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 11);
                cs.setLeading(16);
                cs.newLineAtOffset(56, 780);
                for (String line : lines) {
                    cs.showText(line.replaceAll("[^\\x20-\\x7E]", "")); // Helvetica (WinAnsi): ASCII only
                    cs.newLine();
                }
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not generate the demo PDF", e);
        }
    }
}
