package dev.stageflow.matching.text;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Local, deterministic, multilingual concept vectors. No learned parameters, no external API.
 * Only curated technical concepts contribute; repetitions never increase a score.
 * Text mentions are not proof of ability. Not a hiring or rejection engine.
 */
public final class ConceptMatcher {
    private ConceptMatcher() {}
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N}+#]+");
    private static final Map<String, List<String>> ALIASES = Map.ofEntries(
        Map.entry("Java", List.of("java")),
        Map.entry("Spring Boot", List.of("spring boot", "springboot")),
        Map.entry("Angular", List.of("angular")),
        Map.entry("React", List.of("react", "reactjs", "react js")),
        Map.entry("Python", List.of("python", "بايثون")),
        Map.entry("SQL", List.of("sql", "structured query language")),
        Map.entry("Databases", List.of("database", "databases", "base de donnees", "bases de donnees", "قواعد البيانات", "قاعدة البيانات")),
        Map.entry("Machine learning", List.of("machine learning", "apprentissage automatique", "تعلم الآلة", "التعلم الآلي")),
        Map.entry("Deep learning", List.of("deep learning", "apprentissage profond", "التعلم العميق")),
        Map.entry("Data analysis", List.of("data analysis", "data analytics", "analyse de donnees", "analyse des donnees", "تحليل البيانات")),
        Map.entry("Statistics", List.of("statistics", "statistique", "statistiques", "الإحصاء")),
        Map.entry("Cybersecurity", List.of("cybersecurity", "cyber security", "cybersecurite", "securite informatique", "الأمن السيبراني")),
        Map.entry("Networking", List.of("computer networks", "reseaux informatiques", "شبكات الحاسوب")),
        Map.entry("Docker", List.of("docker")),
        Map.entry("Kubernetes", List.of("kubernetes", "k8s")),
        Map.entry("Terraform", List.of("terraform")),
        Map.entry("Linux", List.of("linux")),
        Map.entry("AWS", List.of("aws", "amazon web services")),
        Map.entry("CI/CD", List.of("ci cd", "continuous integration", "integration continue", "التكامل المستمر")),
        Map.entry("REST API", List.of("rest api", "restful api", "api rest", "api restful")),
        Map.entry("Software testing", List.of("software testing", "unit testing", "tests unitaires", "test logiciel", "اختبار البرمجيات")),
        Map.entry("Git", List.of("git", "github", "gitlab")),
        Map.entry("UX design", List.of("ux design", "user experience design", "design ux", "تصميم تجربة المستخدم")),
        Map.entry("Figma", List.of("figma")),
        Map.entry("Digital marketing", List.of("digital marketing", "marketing digital", "marketing numerique", "التسويق الرقمي")),
        Map.entry("Accounting", List.of("accounting", "comptabilite", "المحاسبة")),
        Map.entry("Financial analysis", List.of("financial analysis", "analyse financiere", "التحليل المالي")),
        Map.entry("Project management", List.of("project management", "gestion de projet", "إدارة المشاريع")),
        Map.entry("Supply chain", List.of("supply chain", "chaine logistique", "سلسلة التوريد")),
        Map.entry("Flutter", List.of("flutter")),
        Map.entry("Pandas", List.of("pandas")),
        Map.entry("Power BI", List.of("power bi", "powerbi")),
        Map.entry("Excel", List.of("excel")),
        Map.entry("TypeScript", List.of("typescript")),
        Map.entry("JavaScript", List.of("javascript")),
        Map.entry("C++", List.of("c++")),
        Map.entry("C#", List.of("c#", "c sharp")),
        Map.entry("Human resources", List.of("human resources", "ressources humaines", "الموارد البشرية")),
        Map.entry("Financial reporting", List.of("financial reporting", "reporting financier", "التقارير المالية")),
        Map.entry("Budgeting", List.of("budgeting", "gestion budgetaire", "إعداد الميزانية")),
        Map.entry("SEO", List.of("seo", "search engine optimization", "referencement naturel", "تحسين محركات البحث")),
        Map.entry("Market research", List.of("market research", "etude de marche", "دراسة السوق")),
        Map.entry("CRM", List.of("crm", "customer relationship management", "gestion relation client", "إدارة علاقات العملاء")),
        Map.entry("Recruitment", List.of("recruitment", "recrutement", "التوظيف")),
        Map.entry("Payroll", List.of("payroll", "gestion de la paie", "الرواتب")),
        Map.entry("Inventory management", List.of("inventory management", "gestion des stocks", "إدارة المخزون")),
        Map.entry("Procurement", List.of("procurement", "achats", "المشتريات")),
        Map.entry("Quality control", List.of("quality control", "controle qualite", "مراقبة الجودة")),
        Map.entry("Lean manufacturing", List.of("lean manufacturing", "lean management", "التصنيع الرشيق")),
        Map.entry("Industrial maintenance", List.of("industrial maintenance", "maintenance industrielle", "الصيانة الصناعية")),
        Map.entry("Textile testing", List.of("textile testing", "essais textiles", "اختبارات النسيج")),
        Map.entry("Colorfastness", List.of("colorfastness", "colour fastness", "solidite des couleurs", "ثبات اللون")),
        Map.entry("Weaving", List.of("weaving", "tissage", "النسيج")),
        Map.entry("Pattern making", List.of("pattern making", "patronage", "إعداد الباترون")),
        Map.entry("Structural analysis", List.of("structural analysis", "calcul de structures", "analyse structurale", "التحليل الإنشائي")),
        Map.entry("AutoCAD", List.of("autocad")),
        Map.entry("BIM", List.of("bim", "building information modeling", "modelisation des informations du batiment", "نمذجة معلومات البناء")),
        Map.entry("Construction management", List.of("construction management", "gestion de chantier", "إدارة البناء")),
        Map.entry("Customer service", List.of("customer service", "service client", "خدمة العملاء")),
        Map.entry("Negotiation", List.of("negotiation", "negociation", "التفاوض")),
        Map.entry("Risk management", List.of("risk management", "gestion des risques", "إدارة المخاطر")),
        Map.entry("Data engineering", List.of("data engineering", "ingenierie des donnees", "هندسة البيانات")),
        Map.entry("Natural language processing", List.of("natural language processing", "nlp", "traitement automatique du langage", "معالجة اللغة الطبيعية")),
        Map.entry("Penetration testing", List.of("penetration testing", "test d intrusion", "اختبار الاختراق")),
        Map.entry("Incident response", List.of("incident response", "reponse aux incidents", "الاستجابة للحوادث")),
        Map.entry("Computer vision", List.of("computer vision", "vision par ordinateur", "الرؤية الحاسوبية")),
        Map.entry("Business analysis", List.of("business analysis", "analyse metier", "تحليل الأعمال")),
        Map.entry("Warehouse management", List.of("warehouse management", "gestion d entrepot", "إدارة المستودعات"))
    );
    private static final Map<String, List<String>> NORMALIZED;
    static {
        Map<String, List<String>> map = new TreeMap<>();
        ALIASES.forEach((concept, aliases) -> map.put(concept, aliases.stream().map(ConceptMatcher::normalize).distinct().toList()));
        NORMALIZED = Collections.unmodifiableMap(map);
    }
    static String normalize(String text) {
        if (text == null) return "";
        String bounded = text.substring(0, Math.min(text.length(), 120_000));
        String s = MARKS.matcher(Normalizer.normalize(bounded.toLowerCase(Locale.ROOT), Normalizer.Form.NFKD)).replaceAll("");
        s = s.replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ى','ي').replace("ـ", "");
        return NON_WORD.matcher(s).replaceAll(" ").strip();
    }
    public static Set<String> concepts(String text) {
        String padded = " " + normalize(text) + " ";
        Set<String> found = new TreeSet<>();
        NORMALIZED.forEach((concept, aliases) -> {
            if (aliases.stream().anyMatch(alias -> padded.contains(" " + alias + " "))) found.add(concept);
        });
        return Collections.unmodifiableSet(found);
    }
    /** Candidate text only: conservative abstention on clauses expressing lack of experience,
     * learning goals or job requirements. Declared skills are added separately by the caller.
     * This is a heuristic, not a general linguistic parser or evidence of proficiency. */
    public static Set<String> profileConcepts(String text) {
        if (text == null) return Set.of();
        String bounded = text.substring(0, Math.min(text.length(), 120_000));
        Set<String> found = new TreeSet<>(), excluded = new TreeSet<>();
        bounded = bounded.replaceAll("(?i)\\bnot only\\b|\\bnon seulement\\b", "");
        for (String clause : bounded.split("[.!?;\\r\\n。؛؟]+")) {
            for (String contrast : clause.split("(?iu)\\b(?:but|however|mais|cependant|pourtant|لكن|ولكن)\\b")) {
                boolean uncertain = false;
                for (String raw : contrast.split("[,،]+")) {
                    String part = normalize(raw);
                    Set<String> mentions = concepts(part);
                    boolean explicitUncertain = UNCERTAIN.matcher(part).find() || LEARNING_LEVEL.matcher(part.replace("machine learning", " ").replace("deep learning", " ")).find();
                    boolean explicitPositive = POSITIVE.matcher(part).find();
                    if (explicitUncertain) uncertain = true;
                    else if (explicitPositive) uncertain = false;
                    (uncertain ? excluded : found).addAll(mentions);
                    if (raw.contains(":") && (explicitUncertain || explicitPositive)) uncertain = false;
                }
            }
        }
        found.removeAll(excluded); // contradictory free-text claims require human confirmation
        return Collections.unmodifiableSet(found);
    }
    private static final Pattern LEARNING_LEVEL = Pattern.compile("(?:^| )(?:learning|beginner|novice|debutant|debutante|مبتدئ)(?: |$)");
    private static final Pattern POSITIVE = Pattern.compile("(?:^| )(?:know|experienced|advanced|proficient|expert|maitrise|avance|confirme|experimente)(?: |$)");
    private static final Pattern UNCERTAIN = Pattern.compile(
        "(?:^| )(?:do not|does not|don t|doesn t|never|no experience|no knowledge|not familiar|not proficient|without experience|lack of|i am learning|i m learning|currently learning|want to learn|looking to learn|beginner in|not yet|ne connais pas|ne maitrise pas|ne sais pas|aucune experience|pas d experience|sans experience|pas de connaissance|pas encore|en cours d apprentissage|souhaite apprendre|je veux apprendre|debutant en|لا اعرف|لا اتقن|ليس لدي خبرة|بدون خبرة|اريد تعلم|اتعلم حاليا)(?: |$)");
    public record Result(Double similarity, List<String> shared, int profileConcepts, int offerConcepts) {}
    public static Result compare(Set<String> profile, Set<String> offer) {
        List<String> shared = profile.stream().filter(offer::contains).sorted().toList();
        // Insufficient evidence is different from a known zero overlap.
        Double score = profile.size() < 2 || offer.size() < 2 ? null : shared.size() / Math.sqrt((double) profile.size() * offer.size());
        return new Result(score, shared, profile.size(), offer.size());
    }
    public static Result compare(String profile, String offer) { return compare(profileConcepts(profile), concepts(offer)); }
}
