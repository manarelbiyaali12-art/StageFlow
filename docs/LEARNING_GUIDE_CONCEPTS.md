# Guide des concepts — de débutant à développeur full stack junior

> Compagnon de [LEARNING_GUIDE.md](LEARNING_GUIDE.md) (qui donne l'ordre des leçons). Ici, **chaque concept** utilisé dans StageFlow est expliqué
> selon les 14 mêmes points : 1 définition · 2 pourquoi il existe · 3 problème résolu · 4 fonctionnement interne · 5 syntaxe · 6 exemple simple hors projet ·
> 7 utilisation réelle dans StageFlow · 8 fichiers · 9 interactions · 10 erreurs fréquentes · 11 bonnes pratiques · 12 questions d'entretien ·
> 13 exercice · 14 correction.
>
> Explications en français (avec un peu de darija quand ça aide : *ya3ni* = c'est-à-dire, *khassk* = il faut que tu), code en anglais.
> Les chemins sont relatifs à la racine du dépôt : `backend/src/main/java/dev/stageflow/…` est abrégé `be/…`, `frontend/src/app/…` est abrégé `fe/…`.
> **Méthode :** lis un concept, ouvre les fichiers cités, fais l'exercice *avant* de lire la correction, coche-le dans `LEARNING_LOG.md`.

## Sommaire
0. [Le parcours complet d'une requête, ligne par ligne](#0-le-parcours-complet-dune-requête-ligne-par-ligne)
1. Bases : [Java](#11-java) · [TypeScript](#12-typescript) · [HTTP & REST](#13-http-et-rest) · [JSON](#14-json)
2. Backend : [IoC & DI](#21-ioc-et-di) · [Spring MVC](#22-spring-mvc) · [Spring Data JPA](#23-spring-data-jpa) · [Hibernate](#24-hibernate) · [Spring Security](#25-spring-security) · [JWT](#26-jwt) · [Transactions](#27-transactions) · [DTO](#28-dto)
3. Frontend : [Components](#31-components) · [Data binding](#32-data-binding) · [Directives](#33-directives) · [Pipes](#34-pipes) · [Routing](#35-routing) · [Services](#36-services) · [Observables](#37-observables) · [RxJS](#38-rxjs) · [Signals](#39-signals) · [Forms](#310-forms) · [Guards](#311-guards) · [Interceptors](#312-interceptors)
4. Qualité & livraison : [Tests](#41-tests) · [Docker](#42-docker) · [CI/CD](#43-cicd) · [Architecture logicielle](#44-architecture-logicielle)
5. [Matrice compétences → fichiers](#5-matrice-compétences--fichiers)

---

## 0. Le parcours complet d'une requête, ligne par ligne

Scénario : Amina clique sur **« Envoyer ma candidature »**. On suit le clic jusqu'à MySQL et retour.

```mermaid
sequenceDiagram
  participant C as ApplyDialogComponent
  participant S as StudentApi
  participant H as HttpClient
  participant I as csrf + auth interceptors
  participant SEC as Spring Security
  participant RC as ApplicationController
  participant SV as StudentApplicationService
  participant R as Repositories
  participant HB as Hibernate
  participant DB as MySQL
  C->>S: apply(offerId, resumeId, coverLetter)
  S->>H: post('/api/v1/internships/12/applications', body)
  H->>I: HttpRequest
  I->>SEC: POST + cookie sf_at + header X-XSRF-TOKEN
  SEC->>RC: AuthUser(id=5, STUDENT)
  RC->>SV: apply(5, 12, ApplyRequest)
  SV->>R: findWithCompanyById, existsBy…, save
  R->>HB: JPQL / entities
  HB->>DB: SQL SELECT / INSERT (1 transaction)
  DB-->>HB: rows, generated ids
  SV-->>RC: StudentApplicationDetail (DTO)
  RC-->>H: 201 Created + JSON
  H-->>C: Observable emits → toast + close dialog
```

**① Composant** — `fe/features/public/apply-dialog.component.ts`
```ts
submit(): void {
  this.submitting.set(true);                                   // signal → le bouton passe en "Envoi…" (désactivé)
  this.api.apply(this.data.offer.id, this.resumeId(), this.cover()).subscribe({   // rien ne part tant qu'on ne s'abonne pas
    next: (app) => { this.toast.success('Application sent 🎉', '…'); this.ref.close(app); },  // succès : on ferme le dialog
    error: (e) => { this.submitting.set(false); this.toast.fromHttp(e, 'Could not submit'); }, // erreur : message lisible (409, 422…)
  });
}
```
**② Service Angular** — `fe/core/api/student.api.ts`
```ts
apply(offerId: number, resumeId: number | null, coverLetter: string): Observable<StudentApplicationDetail> {
  return this.http.post<StudentApplicationDetail>(`/api/v1/internships/${offerId}/applications`, { resumeId, coverLetter });
}   // le type générique dit à TypeScript la forme de la réponse ; HttpClient sérialise l'objet en JSON
```
**③ HttpClient** construit un `HttpRequest` (méthode, URL, corps JSON, en-têtes) et le passe à la chaîne d'intercepteurs déclarée dans
`fe/app.config.ts` : `provideHttpClient(withInterceptors([csrfInterceptor, authInterceptor]), withXsrfConfiguration(…))`.

**④ Intercepteurs** — `fe/core/auth/csrf.interceptor.ts` vérifie qu'un cookie `XSRF-TOKEN` existe (sinon il fait d'abord `GET /api/v1/auth/csrf`) et
ajoute l'en-tête `X-XSRF-TOKEN`. `fe/core/auth/auth.interceptor.ts` laisse passer, et **si la réponse est 401** : rafraîchit la session une seule fois
(`AuthStore.refresh()`, partagé par toutes les requêtes en 401), rejoue la requête, ou appelle `handleSessionLost()` si le refresh échoue.

**⑤ HTTP** — le navigateur envoie :
```http
POST /api/v1/internships/12/applications HTTP/1.1
Cookie: sf_at=eyJhbGciOiJIUzI1NiJ9…; XSRF-TOKEN=3f2c…        ← cookies ajoutés automatiquement (sf_at est HttpOnly : JS ne peut pas le lire)
X-XSRF-TOKEN: 3f2c…                                            ← copié par Angular depuis le cookie lisible
Content-Type: application/json

{"resumeId":3,"coverLetter":"Bonjour…"}
```
En dev, `ng serve` relaie `/api` vers `localhost:8080` (`frontend/proxy.conf.json`) ; en Docker, c'est Nginx (`frontend/nginx.conf`) → même origine, pas de CORS.

**⑥ Spring Security** — `be/security/SecurityConfig.java`, dans l'ordre des filtres :
1. CSRF : compare cookie et en-tête `X-XSRF-TOKEN` → sinon **403**.
2. `CookieBearerTokenResolver` lit le cookie `sf_at` ; `JwtService.decoder()` vérifie signature HS256, expiration, émetteur → sinon **401**.
3. `AuthUserConverter` recharge l'utilisateur en base : suspendu ? → 401. Sinon il crée le principal `AuthUser(id, email, role)`.
4. `authorizeHttpRequests` : `POST /api/v1/internships/*/applications` exige `ROLE_STUDENT` → sinon **403**.

**⑦ Contrôleur REST** — `be/application/ApplicationController.java`
```java
@PostMapping("/internships/{offerId}/applications")      // route HTTP → méthode Java
@ResponseStatus(HttpStatus.CREATED)                       // 201 si tout va bien
public StudentApplicationDetail apply(@AuthenticationPrincipal AuthUser user,   // qui appelle (vient du JWT, pas du corps !)
                                      @PathVariable Long offerId,               // 12, extrait de l'URL
                                      @Valid @RequestBody ApplyRequest req) {   // JSON → record Java, puis validation (@Size…)
    return studentApps.apply(user.id(), offerId, req);    // aucune logique métier ici
}
```
**⑧ Service** — `be/application/StudentApplicationService.java` (classe `@Transactional` : une seule transaction pour toute la méthode)
```java
StudentProfile student = profiles.withSkills(userId);                       // le profil DE L'APPELANT (jamais un id venu du client)
InternshipOffer offer = offers.findWithCompanyById(offerId).orElseThrow(() -> new NotFoundException("Offer not found."));  // 404
if (!offer.isOpenForApplications(today)) throw new BusinessRuleException("offer-closed", "…");     // règle métier dans l'entité → 422
if (applications.existsByOfferIdAndStudentId(offerId, student.getId())) throw new ConflictException("duplicate-application", "…"); // 409
if (req.resumeId() != null) { Resume r = resumes.owned(userId, req.resumeId()); key = storage.copy(r.getStorageKey()); … } // ownership + copie figée du CV
int score = matching.match(student, offer, today).score();                 // Smart Match v1 (règles) stocké pour le recruteur
Application a = applications.save(new Application(offer, student, …, score));                  // INSERT applications
history.save(new ApplicationStatusHistory(a, null, ApplicationStatus.SUBMITTED, student.getUser(), null)); // INSERT history
notifications.notifyAll(team, NotificationType.APPLICATION_RECEIVED, …);   // INSERT notifications (+ outbox e-mail, + événement SSE après commit)
return detailOf(a);                                                         // entité → DTO
```
**⑨ Repository** — `be/application/ApplicationRepository.java` : `existsByOfferIdAndStudentId` est une *derived query* : Spring Data lit le nom de la méthode
et génère `select count(*) > 0 from Application a where a.offer.id = ?1 and a.student.id = ?2`.

**⑩ Hibernate** traduit en SQL, gère le cache de 1er niveau (le *persistence context*) et, au **commit**, envoie les `INSERT`. Il **valide** le schéma au
démarrage (`ddl-auto=validate`) mais ne le modifie jamais (c'est Flyway).

**⑪ MySQL** exécute, vérifie les contraintes (`UNIQUE(offer_id, student_profile_id)` : même si deux clics arrivent en même temps, un seul INSERT passe →
`GlobalExceptionHandler` transforme l'erreur en **409 `duplicate-application`**), puis `COMMIT`.

**⑫ DTO de réponse** — le service renvoie un `record StudentApplicationDetail(…)` ; Jackson le sérialise en JSON ; `201 Created`.
Si une exception a été levée, `be/shared/exception/GlobalExceptionHandler.java` renvoie un **Problem Details** (RFC 9457) : `{"status":409,"code":"duplicate-application",…}`.

**⑬ Retour Angular** — l'`Observable` émet `next(app)` ; le composant ferme le dialog ; le toast s'affiche. Les *signals* modifiés déclenchent un
nouveau rendu **uniquement** des parties du template qui les lisent (application *zoneless*).

**⑭ Interface utilisateur** — l'étudiant est redirigé vers la timeline ; côté recruteur, la notification arrive **en direct** par SSE
(`be/realtime/RealtimeListener.java` après commit → `fe/core/realtime/realtime.service.ts`).

> **Exercice fil rouge :** mets un point d'arrêt (IntelliJ) dans `StudentApplicationService.apply` et un `console.log` dans `submit()`, active
> `SQL_LOG_LEVEL=debug`, postule, et retrouve chaque étape ①→⑭ dans les logs et l'onglet *Network* (DevTools).

---

## 1. Bases

### 1.1 Java
1. **Définition :** langage orienté objet, compilé en *bytecode* exécuté par la JVM ; typage statique. StageFlow utilise Java 25 (LTS).
2. **Pourquoi :** écrire une fois, exécuter partout (JVM), avec un typage fort qui attrape les erreurs à la compilation.
3. **Problème résolu :** des programmes serveur longs, robustes, maintenables par des équipes (outillage, écosystème, performance).
4. **Fonctionnement :** `javac` → `.class` (bytecode) → la JVM charge les classes, l'interpréteur puis le compilateur JIT optimisent le code chaud ; le *garbage collector* libère la mémoire.
5. **Syntaxe :** `public record Point(int x, int y) { }` · `var list = new ArrayList<String>();` · `switch (s) { case A -> …; }` · `Optional<User>`.
6. **Exemple simple :**
   ```java
   record Product(String name, double price) { }
   double total = List.of(new Product("pen", 2), new Product("book", 10)).stream().mapToDouble(Product::price).sum(); // 12.0
   ```
7. **Dans StageFlow :** *records* pour tous les DTO (`AuthDtos`, `OfferDtos`), *enums* avec logique (`ApplicationStatus.canMove…`), *streams* dans `MatchingService`, *switch expressions* dans `projectIdea`.
8. **Fichiers :** `be/application/ApplicationStatus.java`, `be/matching/MatchingEngine.java`, `be/auth/AuthDtos.java`.
9. **Interactions :** les records circulent du service au contrôleur ; les enums sont stockés en texte par JPA (`@Enumerated(STRING)`).
10. **Erreurs fréquentes :** comparer des `String`/`Long` avec `==` (utilise `equals`) ; `NullPointerException` ; modifier une liste immuable (`List.of`) ; oublier `equals/hashCode` sur une entité.
11. **Bonnes pratiques :** immutabilité (records, `final`), `Optional` en retour (pas en paramètre), petites méthodes nommées par l'intention.
12. **Entretien :** différence `record` / classe ? `==` vs `equals` ? Qu'est-ce que le JIT ? *checked* vs *unchecked exceptions* ?
13. **Exercice :** écris une méthode `static String band(int score)` qui renvoie EXCELLENT ≥ 80, GOOD ≥ 60, FAIR ≥ 40, sinon LOW, et teste-la.
14. **Correction :** voir `MatchingEngine.band` ; test : `assertThat(band(80)).isEqualTo("EXCELLENT"); assertThat(band(39)).isEqualTo("LOW");` — teste les **bornes** (39/40, 59/60, 79/80).

### 1.2 TypeScript
1. **Définition :** JavaScript + types statiques, compilé (transpilé) en JavaScript. StageFlow : TS 6, mode `strict` + `strictTemplates`.
2. **Pourquoi :** JavaScript découvre les erreurs à l'exécution ; TS les découvre dans l'éditeur.
3. **Problème :** dans une grosse SPA, une faute de propriété (`user.fulName`) casse silencieusement l'écran.
4. **Fonctionnement :** `tsc` (via le build Angular) vérifie les types puis **efface** les types : le navigateur reçoit du JS normal.
5. **Syntaxe :** `interface Me { id: number; role: Role }` · `type Role = 'STUDENT' | 'RECRUITER'` · génériques `Observable<T>` · `x?: string` · `as const`.
6. **Exemple :** `function total(items: { price: number }[]): number { return items.reduce((s, i) => s + i.price, 0); }`
7. **Dans StageFlow :** `fe/core/api/models.ts` décrit chaque réponse de l'API ; `TranslationKey = keyof typeof en` rend une traduction manquante **impossible à compiler**.
8. **Fichiers :** `fe/core/api/models.ts`, `fe/i18n/en.ts`, `frontend/tsconfig.json`.
9. **Interactions :** les services HTTP typent leurs réponses avec ces interfaces ; les templates sont vérifiés (`strictTemplates`).
10. **Erreurs :** abuser de `any` ; croire que les types existent à l'exécution (ils sont effacés : une API peut renvoyer autre chose) ; oublier `undefined` (notre API **omet** les champs `null`, d'où `auc?: number`).
11. **Bonnes pratiques :** unions littérales plutôt que `string`, `readonly`, pas de `any`, laisser l'inférence travailler.
12. **Entretien :** `interface` vs `type` ? `unknown` vs `any` ? Qu'est-ce qu'un type générique ?
13. **Exercice :** type `Band = 'EXCELLENT'|'GOOD'|'FAIR'|'LOW'` et un `Record<Band, string>` de libellés ; que se passe-t-il si tu oublies une clé ?
14. **Correction :** `const labels: Record<Band, string> = { EXCELLENT: 'Excellent', GOOD: 'Good', FAIR: 'Partial', LOW: 'Low' };` — une clé oubliée = erreur de compilation (même mécanisme que `fr.ts: Dictionary`).

### 1.3 HTTP et REST
1. **Définition :** HTTP = protocole requête/réponse (méthode, URL, en-têtes, corps, code de statut). REST = style d'API où l'URL désigne une **ressource** et la méthode l'**action**.
2. **Pourquoi :** un contrat simple et universel entre un navigateur et un serveur.
3. **Problème :** sans convention, chaque API invente ses verbes (`/doApply?x=…`) ; REST rend l'API prévisible.
4. **Fonctionnement :** connexion TCP (+ TLS en HTTPS), requête texte, réponse avec un code : 2xx succès, 4xx erreur du client, 5xx erreur serveur. *Stateless* : chaque requête porte son authentification (ici le cookie).
5. **Syntaxe :** `GET /api/v1/internships?city=Rabat` (lire) · `POST …/applications` (créer, 201) · `PATCH …/status` (modifier une partie) · `DELETE` (204).
6. **Exemple :** `curl -i https://example.com/api/books/42` → `HTTP/1.1 200 OK` + JSON.
7. **Dans StageFlow :** 94 endpoints sous `/api/v1` (liste générée dans `docs/api/API_DOCUMENTATION.md`) ; 401 = pas connecté, 403 = connecté mais pas le droit, 404 = n'existe pas **ou pas à toi** (on ne révèle pas l'existence), 409 = conflit (doublon), 422 = règle métier.
8. **Fichiers :** tous les `*Controller.java`, `be/shared/exception/GlobalExceptionHandler.java`.
9. **Interactions :** le contrôleur choisit le code (`@ResponseStatus`), le handler global convertit les exceptions en codes.
10. **Erreurs :** `GET` qui modifie des données ; tout renvoyer en 200 avec `{"error":…}` ; verbes dans l'URL.
11. **Bonnes pratiques :** noms au pluriel, versionner (`/v1`), pagination, erreurs normalisées (RFC 9457), idempotence de PUT/DELETE.
12. **Entretien :** 401 vs 403 ? PUT vs PATCH ? Qu'est-ce qu'une méthode idempotente ? Pourquoi « stateless » ?
13. **Exercice :** quelle méthode/URL/code pour « retirer ma candidature 7 » ?
14. **Correction :** `POST /api/v1/me/applications/7/withdraw` → 200 (c'est une **action** métier qui change l'état, pas une suppression : l'historique est conservé).

### 1.4 JSON
1. **Définition :** format texte d'échange de données : objets `{}`, tableaux `[]`, chaînes, nombres, booléens, `null`.
2. **Pourquoi :** lisible, léger, natif en JavaScript.
3. **Problème :** échanger des structures entre Java et TypeScript sans format binaire propriétaire.
4. **Fonctionnement :** côté Spring, **Jackson** convertit objets ↔ JSON ; côté Angular, `HttpClient` fait `JSON.parse`/`JSON.stringify`.
5. **Syntaxe :** `{"score": 53, "band": "FAIR", "criteria": [{"key": "skills", "weight": 44}]}`.
6. **Exemple :** `JSON.parse('{"a":1}').a === 1`.
7. **Dans StageFlow :** dates en ISO-8601 UTC (`"2026-11-27T10:00:00Z"`) ; champs `null` **omis** (`default-property-inclusion: non_null`) ; jamais d'entité sérialisée (DTO).
8. **Fichiers :** `backend/src/main/resources/application.yml` (section jackson), `fe/core/api/models.ts`.
9. **Interactions :** record Java → Jackson → texte → HttpClient → objet TS typé.
10. **Erreurs :** sérialiser une entité JPA (boucles infinies, mot de passe exposé) ; dates avec fuseau implicite ; nombres décimaux d'argent en `double`.
11. **Bonnes pratiques :** DTO dédiés, dates UTC ISO, valider l'entrée (`@Valid`).
12. **Entretien :** pourquoi ne pas renvoyer l'entité `User` en JSON ?
13. **Exercice :** écris le JSON d'un `ApplyRequest` sans CV.
14. **Correction :** `{"resumeId": null, "coverLetter": "Bonjour"}` (ou omettre `resumeId`) ; le record Java aura `resumeId() == null`.

---

## 2. Backend Spring Boot

### 2.1 IoC et DI
1. **Définition :** *Inversion of Control* : ce n'est pas ta classe qui crée ses dépendances, c'est le conteneur Spring. *Dependency Injection* : il les lui **injecte** (ici par constructeur).
2. **Pourquoi :** découpler les classes et pouvoir remplacer une dépendance (vraie base / mock en test).
3. **Problème :** `new MySqlRepository()` partout = impossible à tester, impossible à configurer.
4. **Fonctionnement :** au démarrage, Spring scanne les `@Component/@Service/@Repository/@Controller`, construit un graphe de *beans* (singletons par défaut) et appelle les constructeurs dans le bon ordre.
5. **Syntaxe :** `@Service public class X { private final Y y; public X(Y y) { this.y = y; } }` (un seul constructeur → `@Autowired` inutile).
6. **Exemple :** `class Car { private final Engine e; Car(Engine e) { this.e = e; } }` — en test : `new Car(new FakeEngine())`.
7. **Dans StageFlow :** tout est injecté par constructeur ; `Clock` est un bean (`be/config/TimeConfig.java`) pour pouvoir figer le temps dans les tests.
8. **Fichiers :** `be/application/StudentApplicationService.java`, `be/config/TimeConfig.java`, `be/security/LoginAttemptService.java`.
9. **Interactions :** contrôleur ← service ← repositories ; le test `LoginAttemptServiceTest` passe un `Clock.fixed(...)` et un repository **mocké**.
10. **Erreurs :** injection par champ (`@Autowired private`), dépendances circulaires, beans avec état mutable partagé (singleton !).
11. **Bonnes pratiques :** constructeur + `final`, dépendances vers le bas, une responsabilité par bean.
12. **Entretien :** IoC vs DI ? portée d'un bean ? pourquoi l'injection par constructeur ?
13. **Exercice :** rends `MatchingService` testable sans base : quelles dépendances mocker ?
14. **Correction :** `MatchingEngine` (réel, pur), `SemanticAnalyzer`, `InternshipOfferRepository`, `ApplicationRepository`, `StudentProfileLoader` (mocks), `Clock.fixed`, et la chaîne `"rules"` pour le mode.

### 2.2 Spring MVC
1. **Définition :** la couche web de Spring : un `DispatcherServlet` route chaque requête HTTP vers une méthode de contrôleur.
2. **Pourquoi :** ne pas écrire de servlets à la main (parsing, routing, conversion JSON, validation).
3. **Problème :** transformer `POST /x/12 + JSON` en appel Java typé, et l'inverse.
4. **Fonctionnement :** `DispatcherServlet` → `HandlerMapping` (quelle méthode ?) → *argument resolvers* (`@PathVariable`, `@RequestBody` via Jackson, `@AuthenticationPrincipal`) → validation → méthode → *message converter* (JSON) → réponse.
5. **Syntaxe :** `@RestController @RequestMapping("/api/v1") … @GetMapping("/me/applications/{id}") …`.
6. **Exemple :** `@GetMapping("/hello/{name}") String hello(@PathVariable String name) { return "Hi " + name; }`.
7. **Dans StageFlow :** 16 contrôleurs ; validation `@Valid` sur les records ; erreurs centralisées ; SSE via `SseEmitter` (`be/realtime/StreamController.java`).
8. **Fichiers :** `be/application/ApplicationController.java`, `be/shared/exception/GlobalExceptionHandler.java`, `be/realtime/StreamController.java`.
9. **Interactions :** filtre Security → DispatcherServlet → contrôleur → service ; exceptions → `@RestControllerAdvice`.
10. **Erreurs :** logique métier dans le contrôleur ; renvoyer des entités ; oublier `@Valid` ; attraper les exceptions dans chaque méthode.
11. **Bonnes pratiques :** contrôleurs minces, DTO, codes HTTP explicites, OpenAPI à jour (springdoc).
12. **Entretien :** rôle du DispatcherServlet ? `@Controller` vs `@RestController` ? comment gérer les erreurs globalement ?
13. **Exercice :** ajoute `GET /api/v1/me/applications/count` qui renvoie `{"count": n}`.
14. **Correction :** méthode `@GetMapping("/me/applications/count") Map<String, Long> count(@AuthenticationPrincipal AuthUser u)` qui délègue à un service `countByStudent(profileId)` ; la règle `/api/v1/me/**` de `SecurityConfig` la protège déjà (STUDENT).

### 2.3 Spring Data JPA
1. **Définition :** génère l'implémentation des *repositories* à partir d'interfaces.
2. **Pourquoi :** supprimer le code répétitif (CRUD, pagination).
3. **Problème :** écrire 50 fois `entityManager.createQuery(...)`.
4. **Fonctionnement :** au démarrage, Spring crée un proxy pour chaque interface `JpaRepository` ; il analyse les noms de méthodes (*derived queries*), lit `@Query`, applique `@EntityGraph` et les `Specification`.
5. **Syntaxe :** `interface ApplicationRepository extends JpaRepository<Application, Long> { boolean existsByOfferIdAndStudentId(Long o, Long s); }`.
6. **Exemple :** `List<Book> findByAuthorOrderByYearDesc(String author);`.
7. **Dans StageFlow :** recherche multicritère par `Specification` (`be/internship/OfferSpecifications.java`), verrou pessimiste (`@Lock(PESSIMISTIC_WRITE)` dans `RefreshTokenRepository`), requêtes de mise à jour atomiques (`@Modifying`), upsert natif (`LoginThrottleRepository`).
8. **Fichiers :** `be/application/ApplicationRepository.java`, `be/internship/OfferSpecifications.java`, `be/auth/RefreshTokenRepository.java`.
9. **Interactions :** les services appellent les repositories ; Hibernate exécute.
10. **Erreurs :** N+1 (charger une liste puis une relation par élément) ; `@Modifying` sans `clearAutomatically` puis lire une entité périmée (bug réel corrigé en 1.1 : voir `UserTokenService.consume`).
11. **Bonnes pratiques :** projections/`@EntityGraph` pour les listes, pagination, requêtes agrégées pour les statistiques.
12. **Entretien :** qu'est-ce que le problème N+1 et comment le corriger ?
13. **Exercice :** écris la méthode qui compte les offres publiées d'une entreprise.
14. **Correction :** `long countByCompanyIdAndStatus(Long companyId, OfferStatus status);` → `select count(*) … where company_id=? and status=?`.

### 2.4 Hibernate
1. **Définition :** l'implémentation JPA (ORM) : fait correspondre classes Java et tables SQL.
2. **Pourquoi :** manipuler des objets plutôt que des lignes, et laisser l'ORM écrire le SQL standard.
3. **Problème :** le *mismatch* objet/relationnel (héritage, associations, identité).
4. **Fonctionnement :** *persistence context* = cache des entités de la transaction ; *dirty checking* : au commit, il compare l'état et génère les `UPDATE` ; chargement `LAZY` via proxies.
5. **Syntaxe :** `@Entity @Table(name="applications") class Application { @Id @GeneratedValue Long id; @ManyToOne(fetch = LAZY) InternshipOffer offer; }`.
6. **Exemple :** `Book b = em.find(Book.class, 1L); b.setTitle("New");` → au commit : `UPDATE book SET title='New' WHERE id=1`.
7. **Dans StageFlow :** `ddl-auto=validate` (le schéma vient de Flyway), `open-in-view=false` (pas de LAZY hors transaction), invariants dans les entités (`Application.transitionTo`).
8. **Fichiers :** `be/application/Application.java`, `be/internship/InternshipOffer.java`, `backend/src/main/resources/application.yml`.
9. **Interactions :** repositories → EntityManager → JDBC → MySQL.
10. **Erreurs :** `LazyInitializationException` ; `EAGER` partout ; `toString()` qui parcourt les relations ; `ddl-auto=update` en prod.
11. **Bonnes pratiques :** LAZY par défaut, DTO construits dans la transaction, schéma versionné (Flyway).
12. **Entretien :** qu'est-ce que le dirty checking ? pourquoi `open-in-view=false` ?
13. **Exercice :** pourquoi `application.getOffer().getTitle()` peut planter dans un contrôleur ?
14. **Correction :** `offer` est LAZY et la transaction est fermée (open-in-view désactivé) → `LazyInitializationException` ; il faut construire le DTO dans le service (ou un `@EntityGraph`).

### 2.5 Spring Security
1. **Définition :** framework d'authentification (qui es-tu ?) et d'autorisation (as-tu le droit ?) fondé sur une **chaîne de filtres** servlet.
2. **Pourquoi :** la sécurité est transverse et piégeuse ; un framework éprouvé évite de réinventer.
3. **Problème :** vérifier identité, rôle, CSRF, CORS, en-têtes… sur **chaque** requête, avant le contrôleur.
4. **Fonctionnement :** `SecurityFilterChain` = liste ordonnée de filtres ; le `SecurityContext` contient l'`Authentication` de la requête ; `authorizeHttpRequests` décide.
5. **Syntaxe :** `http.authorizeHttpRequests(a -> a.requestMatchers("/api/v1/admin/**").hasRole("ADMIN").anyRequest().authenticated())`.
6. **Exemple :** une API qui exige `ROLE_USER` partout sauf `/public/**`.
7. **Dans StageFlow :** **deux** chaînes : port de management 9091 (Actuator) et API ; JWT en cookie ; CSRF *double-submit* ; BCrypt(12) ; throttling en base ; vérification de propriété dans les services (404 si pas à toi).
8. **Fichiers :** `be/security/SecurityConfig.java`, `CookieBearerTokenResolver.java`, `AuthUserConverter.java`, `LoginAttemptService.java`.
9. **Interactions :** filtres → `AuthUser` → `@AuthenticationPrincipal` dans les contrôleurs → services qui vérifient l'appartenance.
10. **Erreurs :** croire que cacher un bouton en Angular suffit ; `permitAll` trop large ; désactiver CSRF avec des cookies ; oublier l'IDOR (vérifier l'id de la ressource).
11. **Bonnes pratiques :** refuser par défaut (`anyRequest().authenticated()`), autorisation au niveau ressource, tests d'accès (`AccessControlIntegrationTest`).
12. **Entretien :** authentification vs autorisation ? qu'est-ce qu'une IDOR ? pourquoi CSRF avec des cookies ?
13. **Exercice :** comment empêcher un étudiant de lire la candidature d'un autre ?
14. **Correction :** charger la candidature puis comparer son propriétaire à l'appelant, 404 sinon — c'est `StudentApplicationService.owned()` :
    `if (!a.getStudent().getUser().getId().equals(userId)) throw new NotFoundException("Application not found.");` — test : `AccessControlIntegrationTest`.

### 2.6 JWT
1. **Définition :** *JSON Web Token* : `header.payload.signature` en Base64URL, signé (ici HMAC-SHA256).
2. **Pourquoi :** prouver l'identité sans session serveur à chaque requête.
3. **Problème :** passer à l'échelle sans stocker les sessions en mémoire.
4. **Fonctionnement :** le serveur signe `{sub, role, exp, iss}` avec un secret ; à chaque requête il vérifie la signature et l'expiration — **pas** de lecture en base nécessaire (StageFlow recharge quand même l'utilisateur pour bloquer un compte suspendu).
5. **Syntaxe :** `JwtClaimsSet.builder().subject("5").claim("role","STUDENT").expiresAt(now.plus(15, MINUTES))`.
6. **Exemple :** décode un JWT sur jwt.io : le payload est **lisible** (pas chiffré !).
7. **Dans StageFlow :** accès 15 min dans un cookie **HttpOnly** `sf_at` ; refresh token opaque 14 jours (`sf_rt`) avec **rotation** et détection de réutilisation (ADR-015).
8. **Fichiers :** `be/security/JwtService.java`, `be/security/AuthCookies.java`, `be/auth/AuthService.java`.
9. **Interactions :** login → cookies ; requêtes → décodage ; 401 → `authInterceptor` → `/auth/refresh`.
10. **Erreurs :** mettre le JWT dans `localStorage` (vol par XSS) ; secret faible ; durée longue sans révocation ; données sensibles dans le payload.
11. **Bonnes pratiques :** courte durée + refresh révocable, cookies HttpOnly/Secure/SameSite, secret ≥ 48 caractères (vérifié par `ProductionGuard`).
12. **Entretien :** comment révoquer un JWT ? pourquoi un refresh token ? stockage côté client ?
13. **Exercice :** que se passe-t-il si un attaquant rejoue un vieux refresh token ?
14. **Correction :** il est révoqué (ROTATED) depuis plus de 10 s → `REUSE_DETECTED` : **toute la famille** est révoquée, l'attaquant et la victime sont déconnectés, un audit est écrit (`RefreshTokenConcurrencyIntegrationTest`).

### 2.7 Transactions
1. **Définition :** un groupe d'opérations « tout ou rien » (ACID).
2. **Pourquoi :** ne jamais laisser la base dans un état à moitié modifié.
3. **Problème :** candidature créée mais historique absent si une erreur survient au milieu.
4. **Fonctionnement :** `@Transactional` crée un proxy qui ouvre la transaction avant la méthode et fait `commit` (ou `rollback` sur `RuntimeException`) après ; MySQL InnoDB en REPEATABLE READ par défaut.
5. **Syntaxe :** `@Transactional(readOnly = true)` · `@Transactional(propagation = REQUIRES_NEW)` · `TransactionTemplate`.
6. **Exemple :** virement bancaire : débit + crédit dans la même transaction.
7. **Dans StageFlow :** postuler = application + historique + notifications + e-mail outbox **dans une transaction** ; échec de login enregistré en `REQUIRES_NEW` (il doit survivre au rollback) ; dispatcher : une transaction courte par e-mail ; événements SSE **après commit**.
8. **Fichiers :** `be/application/StudentApplicationService.java`, `be/security/LoginAttemptService.java`, `be/mail/EmailDispatcher.java`, `be/realtime/RealtimeListener.java`.
9. **Interactions :** services transactionnels → repositories ; listeners `AFTER_COMMIT`.
10. **Erreurs :** appeler une méthode `@Transactional` depuis la même classe (le proxy est contourné) ; longues transactions (appel SMTP dedans) ; ignorer l'isolation (bug MVCC corrigé en 1.1 avec `FOR UPDATE`).
11. **Bonnes pratiques :** transaction au niveau service, courte ; effets externes après commit (outbox, events).
12. **Entretien :** propagation REQUIRED vs REQUIRES_NEW ? niveaux d'isolation ? pourquoi l'outbox ?
13. **Exercice :** pourquoi n'envoie-t-on pas l'e-mail directement dans `apply()` ?
14. **Correction :** si l'envoi réussit puis la transaction échoue → e-mail pour une action annulée ; si SMTP est lent → transaction bloquée. L'outbox écrit l'e-mail **dans** la transaction et l'envoie après (ADR-018).

### 2.8 DTO
1. **Définition :** *Data Transfer Object* : objet dédié à l'échange (entrée/sortie de l'API), distinct de l'entité.
2. **Pourquoi :** contrôler exactement ce qui entre et sort.
3. **Problème :** exposer `passwordHash`, créer des boucles JSON, ou laisser un client modifier `role` (*mass assignment*).
4. **Fonctionnement :** le contrôleur reçoit un record d'entrée validé ; le service renvoie un record de sortie construit à partir des entités.
5. **Syntaxe :** `public record ApplyRequest(Long resumeId, @Size(max = 4000) String coverLetter) { }`.
6. **Exemple :** `record UserView(Long id, String name) { static UserView from(User u) { return new UserView(u.getId(), u.getName()); } }`.
7. **Dans StageFlow :** un fichier `*Dtos.java` par module ; la vue recruteur et la vue étudiant d'une même candidature sont **deux DTO différents** (les notes internes n'apparaissent que côté recruteur — testé).
8. **Fichiers :** `be/application/ApplicationDtos.java`, `be/auth/AuthDtos.java`, `be/interview/InterviewDtos.java`.
9. **Interactions :** Jackson ↔ record ↔ service ↔ entité.
10. **Erreurs :** réutiliser l'entité comme DTO ; un DTO « fourre-tout » ; validation absente.
11. **Bonnes pratiques :** records immuables, validation Bean Validation, un DTO par cas d'usage.
12. **Entretien :** pourquoi un DTO ? qu'est-ce que le mass assignment ?
13. **Exercice :** pourquoi `RegisterRequest` n'a pas de champ `role` libre ?
14. **Correction :** un client pourrait envoyer `"role":"ADMIN"` ; le DTO accepte seulement `accountType` STUDENT/RECRUITER (et le test `cannotSelfRegisterAsAdmin…` le vérifie).

---

## 3. Frontend Angular

### 3.1 Components
1. **Définition :** une classe TypeScript + un template HTML + des styles, qui gère une partie de l'écran.
2. **Pourquoi :** découper une interface complexe en briques réutilisables et testables.
3. **Problème :** une page de 2 000 lignes impossible à maintenir.
4. **Fonctionnement :** Angular compile le template en instructions de rendu ; en mode *zoneless*, il re-rend un composant quand un **signal** lu par son template change (ou un événement du template).
5. **Syntaxe :** `@Component({ selector: 'sf-offer-card', imports: [...], templateUrl: './x.html', styleUrl: './x.scss' }) export class OfferCardComponent { readonly offer = input.required<OfferCard>(); }`.
6. **Exemple :** `@Component({ selector: 'app-hello', template: '<p>Hello {{ name() }}</p>' }) class Hello { name = input('world'); }`.
7. **Dans StageFlow :** composants *standalone* (pas de NgModule), un dossier par page ; depuis 1.1, chaque composant a ses fichiers `.ts/.html/.scss` séparés ; composants partagés dans `fe/shared` (match panel, score ring, error state).
8. **Fichiers :** `fe/shared/offer-card.component.ts`, `fe/shared/match-panel.component.*`, `fe/features/admin/admin-dashboard/*`.
9. **Interactions :** parent → enfant par `input()`, enfant → parent par `output()` ; services injectés pour les données.
10. **Erreurs :** logique HTTP dans le template ; composant géant ; oublier d'importer un composant enfant dans `imports` (erreur avec `strictStandalone`).
11. **Bonnes pratiques :** composants « présentation » (inputs/outputs) vs « conteneur » (charge les données) ; `OnPush`/signals ; accessibilité dans le template.
12. **Entretien :** cycle de vie d'un composant ? standalone vs NgModule ? smart vs dumb component ?
13. **Exercice :** crée `sf-band-badge` qui affiche un libellé coloré selon `band`.
14. **Correction :** `readonly band = input.required<'EXCELLENT'|'GOOD'|'FAIR'|'LOW'>();` + template `<span class="badge" [attr.data-band]="band()">{{ ('match.band.' + band()) | td }}</span>` + styles par `[data-band]`.

### 3.2 Data binding
1. **Définition :** lien automatique entre les données du composant et le DOM.
2. **Pourquoi :** ne plus écrire `document.getElementById(...).textContent = …`.
3. **Problème :** garder l'écran synchronisé avec l'état.
4. **Fonctionnement :** le compilateur génère du code qui met à jour uniquement les nœuds dont l'expression a changé.
5. **Syntaxe :** interpolation `{{ x }}` · propriété `[disabled]="busy()"` · attribut `[attr.aria-label]` · classe `[class.ok]` · style `[style.width.%]` · événement `(click)="save()"` · double sens `[(ngModel)]` / `model()`.
6. **Exemple :** `<input [value]="name()" (input)="name.set($any($event.target).value)">`.
7. **Dans StageFlow :** barres de score `[style.width.%]="(c.earned / c.weight) * 100"`, `[attr.dir]` pour isoler l'anglais dans une page arabe, `(click)` partout.
8. **Fichiers :** `fe/shared/match-panel.component.html`, `fe/features/student/resume-manager.component.ts`.
9. **Interactions :** template ↔ signals du composant ; événements → méthodes → services.
10. **Erreurs :** appeler des fonctions coûteuses dans le template ; confondre attribut et propriété (`aria-*` exige `[attr.]`).
11. **Bonnes pratiques :** expressions simples, `computed()` pour les dérivations.
12. **Entretien :** property binding vs attribute binding ? one-way vs two-way ?
13. **Exercice :** désactive un bouton pendant un envoi.
14. **Correction :** `<button [disabled]="submitting()" (click)="submit()">` avec `submitting = signal(false)` (voir `apply-dialog.component.ts`).

### 3.3 Directives
1. **Définition :** instructions qui modifient le DOM ou le comportement d'un élément (structurelles ou d'attribut).
2. **Pourquoi :** réutiliser un comportement sans créer de composant.
3. **Problème :** répéter la même logique (glisser-déposer, focus, lien) sur de nombreux éléments.
4. **Fonctionnement :** une classe `@Directive` attachée à un sélecteur ; elle reçoit l'élément hôte et peut écouter ses événements.
5. **Syntaxe :** control flow intégré `@if (x) { } @else { }`, `@for (o of offers(); track o.id) { }` ; directives d'attribut `routerLink`, `cdkDrag`, `cdkTrapFocus`, `lucideIcon`.
6. **Exemple :** `@Directive({ selector: '[appAutofocus]' }) class Autofocus { constructor() { inject(ElementRef).nativeElement.focus(); } }`.
7. **Dans StageFlow :** Kanban avec `cdkDropList`/`cdkDrag` (+ alternative clavier par menu `cdkMenu`), `cdkTrapFocus` dans la palette de commandes, `@for … track` partout.
8. **Fichiers :** `fe/features/recruiter/pipeline.component.html`, `fe/shared/command-palette.component.ts`.
9. **Interactions :** la directive CDK émet `(cdkDropListDropped)` → le composant appelle l'API → rollback si refus.
10. **Erreurs :** `@for` sans `track` pertinent (re-création du DOM) ; glisser-déposer sans alternative clavier (accessibilité).
11. **Bonnes pratiques :** préférer le control flow intégré, toujours une alternative au drag & drop.
12. **Entretien :** directive structurelle vs d'attribut ? pourquoi `track` ?
13. **Exercice :** affiche « Aucune offre » quand la liste est vide.
14. **Correction :** `@for (o of offers(); track o.id) { <sf-offer-card [offer]="o" /> } @empty { <p>{{ 'explore.empty' | t }}</p> }` (adapte la clé à ton dictionnaire).

### 3.4 Pipes
1. **Définition :** fonction de transformation utilisée dans le template : `{{ valeur | pipe:arg }}`.
2. **Pourquoi :** formater sans polluer le composant.
3. **Problème :** dates, nombres, traductions répétés dans chaque template.
4. **Fonctionnement :** un pipe *pur* n'est ré-exécuté que si son entrée change (référence) ; un pipe impur à chaque détection.
5. **Syntaxe :** `@Pipe({ name: 'timeAgo' }) export class TimeAgoPipe implements PipeTransform { transform(v: string): string { … } }`.
6. **Exemple :** `{{ price | currency:'MAD' }}`, `{{ d | date:'mediumDate' }}`.
7. **Dans StageFlow :** `timeAgo` (localisé), `t` (traduction, pur : la langue est fixe pendant la vie de la page — changer de langue recharge la page, ADR-023), `td` (clé dynamique), `number`, `date` avec `LOCALE_ID`.
8. **Fichiers :** `fe/shared/time-ago.pipe.ts`, `fe/i18n/i18n.ts`.
9. **Interactions :** les pipes lisent `currentLang` ; `provideI18n()` enregistre les données de locale fr/ar.
10. **Erreurs :** pipe impur coûteux ; logique métier dans un pipe.
11. **Bonnes pratiques :** pipes purs et petits, testés (`i18n.spec.ts`).
12. **Entretien :** pur vs impur ? pourquoi le pipe `async` est-il impur ?
13. **Exercice :** pipe `initials` : « Amina El Idrissi » → « AE ».
14. **Correction :** `transform(n: string) { return n.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0].toUpperCase()).join(''); }` + un test Vitest avec un nom à un seul mot.

### 3.5 Routing
1. **Définition :** associer une URL à un composant (page) côté navigateur, sans recharger la page.
2. **Pourquoi :** une SPA a besoin d'URLs partageables, du bouton retour, du lazy loading.
3. **Problème :** télécharger toute l'application dès la première page.
4. **Fonctionnement :** le `Router` lit l'URL, parcourt l'arbre de routes, exécute les guards, télécharge le chunk (`loadComponent`) et l'affiche dans `<router-outlet>`.
5. **Syntaxe :** `{ path: 'internships/:id', loadComponent: () => import('./…').then(m => m.InternshipDetailComponent) }` ; `withComponentInputBinding()` → `:id` devient un `input()`.
6. **Exemple :** `routerLink="/internships/12"`, `router.navigate(['/login'], { queryParams: { returnUrl } })`.
7. **Dans StageFlow :** chaque page est lazy ; layouts public/espace connecté ; `returnUrl` sécurisé (`safeReturnUrl` empêche l'*open redirect*) ; titres de page.
8. **Fichiers :** `fe/app.routes.ts`, `fe/core/auth/session-policy.ts`.
9. **Interactions :** routes → guards → composants ; `AuthStore.handleSessionLost()` navigue vers `/login?expired=1&returnUrl=…`.
10. **Erreurs :** rediriger vers une URL fournie par l'utilisateur sans contrôle (open redirect) ; tout charger en eager.
11. **Bonnes pratiques :** lazy loading, guards pour l'UX, la sécurité reste au backend.
12. **Entretien :** lazy loading ? qu'est-ce qu'un open redirect ?
13. **Exercice :** pourquoi `safeReturnUrl('//evil.com')` doit renvoyer `null` ?
14. **Correction :** `//evil.com` est une URL absolue « relative au protocole » : la suivre enverrait l'utilisateur sur un autre site ; seule une URL qui commence par un unique `/` interne est acceptée (`session-policy.spec.ts`).

### 3.6 Services
1. **Définition :** classe injectable qui porte une responsabilité (accès API, état partagé, utilitaire).
2. **Pourquoi :** séparer la logique des composants et la partager.
3. **Problème :** dupliquer les appels HTTP dans chaque page.
4. **Fonctionnement :** `@Injectable({ providedIn: 'root' })` → un singleton créé à la première injection (`inject(StudentApi)`).
5. **Syntaxe :** `@Injectable({ providedIn: 'root' }) export class StudentApi { private readonly http = inject(HttpClient); … }`.
6. **Exemple :** un `CartService` qui garde le panier d'une boutique.
7. **Dans StageFlow :** API typées par domaine (`student.api.ts`, `recruiter.api.ts`, `admin.api.ts`), stores (`AuthStore`, `NotificationsStore`), `RealtimeService`, `ToastService`.
8. **Fichiers :** `fe/core/api/*.ts`, `fe/core/auth/auth.store.ts`, `fe/core/realtime/realtime.service.ts`.
9. **Interactions :** composants → services → HttpClient ; `AuthStore.setUser()` démarre/arrête les notifications et le flux SSE.
10. **Erreurs :** s'abonner dans le service et oublier de se désabonner ; état dupliqué entre services.
11. **Bonnes pratiques :** un propriétaire par état, services API sans état, `inject()`.
12. **Entretien :** `providedIn: 'root'` ? différence service/composant ?
13. **Exercice :** ajoute `withdraw(id)` à `StudentApi`.
14. **Correction :** `withdraw(id: number): Observable<StudentApplicationDetail> { return this.http.post<StudentApplicationDetail>(\`${this.base}/applications/${id}/withdraw\`, {}); }`.

### 3.7 Observables
1. **Définition :** flux de valeurs asynchrones (0, 1 ou plusieurs), *paresseux* : rien ne se passe sans `subscribe`.
2. **Pourquoi :** unifier requêtes HTTP, événements, timers.
3. **Problème :** callbacks imbriqués, annulation impossible.
4. **Fonctionnement :** un Observable appelle `next/error/complete` sur l'abonné ; `unsubscribe` annule (pour HTTP : la requête est abandonnée).
5. **Syntaxe :** `this.http.get<T>(url).subscribe({ next: v => …, error: e => … })`.
6. **Exemple :** `interval(1000).pipe(take(3)).subscribe(console.log)` → 0, 1, 2.
7. **Dans StageFlow :** tous les appels HTTP ; `loadState()` convertit un Observable en signaux `loading/error/data` ; `toSignal`/`toObservable` pour passer de l'un à l'autre.
8. **Fichiers :** `fe/shared/async-state.ts`, `fe/core/api/student.api.ts`.
9. **Interactions :** services renvoient des Observables ; composants s'abonnent ou passent par `loadState`.
10. **Erreurs :** oublier `subscribe` (« ma requête ne part pas ») ; fuites mémoire (abonnements infinis) ; abonnements imbriqués.
11. **Bonnes pratiques :** `takeUntilDestroyed()`, opérateurs plutôt que `subscribe` imbriqués.
12. **Entretien :** Observable vs Promise vs Signal ?
13. **Exercice :** pourquoi `this.api.apply(...)` sans `.subscribe()` n'envoie rien ?
14. **Correction :** l'Observable HTTP est froid et paresseux : la requête ne part qu'à l'abonnement (et une nouvelle requête part à chaque abonnement).

### 3.8 RxJS
1. **Définition :** bibliothèque d'opérateurs pour composer des Observables.
2. **Pourquoi :** exprimer « attendre que l'utilisateur arrête de taper, puis chercher, en annulant la recherche précédente » en 4 lignes.
3. **Problème :** courses entre requêtes (résultats dans le désordre), requêtes inutiles.
4. **Fonctionnement :** chaque opérateur renvoie un nouvel Observable ; `pipe()` les enchaîne.
5. **Syntaxe :** `debounceTime`, `distinctUntilChanged`, `switchMap`, `catchError`, `shareReplay`, `finalize`.
6. **Exemple :** `fromEvent(input, 'input').pipe(debounceTime(300), map(e => e.target.value), switchMap(q => search(q)))`.
7. **Dans StageFlow :** recherche (`debounceTime(300)` + `switchMap` qui annule l'ancienne requête) ; **un seul refresh partagé** par `shareReplay` dans `AuthStore.refresh()` ; reconnexion SSE avec backoff.
8. **Fichiers :** `fe/features/public/explore.component.ts`, `fe/core/auth/auth.store.ts`, `fe/core/auth/auth.interceptor.ts`.
9. **Interactions :** inputs → Subject → opérateurs → API → signaux de la page.
10. **Erreurs :** `mergeMap` au lieu de `switchMap` (résultats dans le désordre) ; `catchError` qui tue le flux principal.
11. **Bonnes pratiques :** gérer l'erreur **dans** le `switchMap` (le flux survit), `takeUntilDestroyed`.
12. **Entretien :** `switchMap` vs `mergeMap` vs `concatMap` vs `exhaustMap` ?
13. **Exercice :** que se passe-t-il si 3 requêtes reçoivent 401 en même temps ?
14. **Correction :** elles appellent toutes `auth.refresh()`, qui renvoie **le même** Observable partagé (`shareReplay`) → un seul `POST /auth/refresh`, puis chacune est rejouée (test « single shared refresh » dans `auth.interceptor.spec.ts`).

### 3.9 Signals
1. **Définition :** valeur réactive synchrone : `signal()` (modifiable), `computed()` (dérivée), `effect()` (effet de bord).
2. **Pourquoi :** une réactivité fine et simple, sans Zone.js.
3. **Problème :** détection de changements globale coûteuse, état difficile à suivre.
4. **Fonctionnement :** lire un signal dans un template/computed enregistre une dépendance ; le modifier marque seulement les consommateurs comme « à recalculer ».
5. **Syntaxe :** `count = signal(0); double = computed(() => this.count() * 2); this.count.update(c => c + 1);`.
6. **Exemple :** compteur de panier qui met à jour le badge automatiquement.
7. **Dans StageFlow :** application *zoneless* ; `AuthStore.user`, `sessionExpired`, `NotificationsStore.unread`, `RealtimeService.status` (indicateur « live ») ; inputs de composants (`input()`).
8. **Fichiers :** `fe/core/auth/auth.store.ts`, `fe/core/api/notifications.store.ts`, `fe/shared/match-panel.component.ts`.
9. **Interactions :** services exposent des signaux en lecture ; templates les lisent ; `toSignal` pour un Observable.
10. **Erreurs :** modifier un signal dans un `computed` ; `effect` pour dériver une valeur (utilise `computed`) ; muter un objet sans `set` (pas de notification).
11. **Bonnes pratiques :** exposer `asReadonly()`, immutabilité (`update(list => [...list, x])`).
12. **Entretien :** signal vs Observable ? pourquoi zoneless ?
13. **Exercice :** affiche « 99+ » si plus de 99 notifications non lues.
14. **Correction :** `badge = computed(() => this.unread() > 99 ? '99+' : String(this.unread()));`.

### 3.10 Forms
1. **Définition :** gestion des formulaires : valeurs, validation, états (touched, dirty, pending).
2. **Pourquoi :** validation cohérente, messages d'erreur, soumission contrôlée.
3. **Problème :** valider un mot de passe fort, comparer deux champs, vérifier côté serveur (async).
4. **Fonctionnement :** Reactive Forms = un arbre `FormGroup/FormControl` créé en TS, lié au template par `[formGroup]`/`formControlName`.
5. **Syntaxe :** `form = this.fb.group({ email: ['', [Validators.required, Validators.email]] })` avec `NonNullableFormBuilder` (types non-null).
6. **Exemple :** login avec `email` et `password` requis.
7. **Dans StageFlow :** validateurs maison `strongPassword`, `matchFields`, validateur **asynchrone** `invitedEmailValidator` (`updateOn: 'blur'`), indicateur de force, éditeur d'offre multi-étapes.
8. **Fichiers :** `fe/features/auth/register.component.ts`, `fe/features/auth/password-validators.ts` (+ `.spec.ts`), `fe/features/recruiter/offer-editor.component.ts`.
9. **Interactions :** formulaire → service API → erreurs serveur (Problem Details `errors`) remontées sur les champs.
10. **Erreurs :** ne valider que côté client ; messages d'erreur non liés au champ (`aria-describedby`) ; soumettre deux fois.
11. **Bonnes pratiques :** mêmes règles côté serveur (`@Valid`), formulaires typés, désactiver pendant l'envoi.
12. **Entretien :** template-driven vs reactive ? validateur asynchrone ?
13. **Exercice :** validateur « au moins un chiffre ».
14. **Correction :** `const hasDigit: ValidatorFn = (c) => /\d/.test(c.value ?? '') ? null : { digit: true };` + test avec `'abc'` (erreur) et `'abc1'` (ok).

### 3.11 Guards
1. **Définition :** fonctions exécutées par le routeur avant d'activer une route (`CanActivateFn`).
2. **Pourquoi :** éviter d'afficher une page à quelqu'un qui ne doit pas la voir.
3. **Problème :** un visiteur tape `/admin` dans la barre d'adresse.
4. **Fonctionnement :** le guard renvoie `true`, `false` ou un `UrlTree` (redirection), éventuellement de façon asynchrone (Observable).
5. **Syntaxe :** `export const authGuard: CanActivateFn = (route, state) => inject(AuthStore).user() ? true : inject(Router).createUrlTree(['/login'])`.
6. **Exemple :** bloquer `/checkout` si le panier est vide.
7. **Dans StageFlow :** `roleGuard('STUDENT')`, `authGuard`, `guestGuard` ; ils **attendent** que la session soit restaurée (`auth.ready`) ; ajoutent `expired=1` si la session a été perdue (corrigé en 1.1, y compris pendant le démarrage).
8. **Fichiers :** `fe/core/auth/role.guard.ts` (+ `.spec.ts`), `fe/app.routes.ts`.
9. **Interactions :** guards ← `AuthStore` (signaux `ready`, `user`, `sessionExpired`).
10. **Erreurs :** croire qu'un guard **sécurise** (non : l'API le fait) ; décider avant que la session soit chargée (faux « non connecté »).
11. **Bonnes pratiques :** guards = UX ; tests de chaque redirection.
12. **Entretien :** un guard suffit-il pour la sécurité ? pourquoi attendre `ready` ?
13. **Exercice :** écris le test « un recruteur sur une route étudiant va sur /forbidden ».
14. **Correction :** `auth.user.set({ ...ME, role: 'RECRUITER' }); const r = await run(roleGuard('STUDENT')); expect(router.serializeUrl(r as UrlTree)).toBe('/forbidden');` (modèle : `role.guard.spec.ts`).

### 3.12 Interceptors
1. **Définition :** fonctions placées entre `HttpClient` et le réseau, qui voient passer chaque requête et réponse.
2. **Pourquoi :** gérer au même endroit ce qui concerne **toutes** les requêtes.
3. **Problème :** répéter dans chaque service l'en-tête CSRF, le refresh sur 401, la redirection de session expirée.
4. **Fonctionnement :** chaîne de fonctions `(req, next) => next(req).pipe(...)` dans l'ordre de `withInterceptors([...])`.
5. **Syntaxe :** `export const authInterceptor: HttpInterceptorFn = (req, next) => next(req).pipe(catchError(err => …))`.
6. **Exemple :** ajouter `Accept-Language` à chaque requête.
7. **Dans StageFlow :** `csrfInterceptor` (ré-amorce le cookie XSRF s'il a disparu — bug réel trouvé en E2E), `authInterceptor` (refresh unique, rejeu, `HttpContextToken RETRIED` contre les boucles, `handleSessionLost`).
8. **Fichiers :** `fe/core/auth/auth.interceptor.ts` (+ `.spec.ts`, 7 tests dont la régression du bug 1.0), `fe/core/auth/csrf.interceptor.ts`.
9. **Interactions :** interceptors → `AuthStore` → `Router`.
10. **Erreurs :** boucle infinie (refresh qui reçoit 401 et se relance) ; rafraîchir N fois pour N requêtes ; rediriger depuis une page publique.
11. **Bonnes pratiques :** marquer les requêtes rejouées, exclure les endpoints d'auth, tester avec `HttpTestingController`.
12. **Entretien :** comment éviter les refresh multiples ? comment tester un interceptor ?
13. **Exercice :** que faisait le bug de 1.0 et comment le test le prouve ?
14. **Correction :** `refresh()` vidait l'utilisateur avant que l'interceptor vérifie « avait-il une session ? » → pas de redirection, l'utilisateur restait sur une page morte. Le test REGRESSION simule refresh → 401 et vérifie `router.url === '/login?expired=1&returnUrl=%2Fstudent%2Fapplications'`.

---

## 4. Qualité et livraison

### 4.1 Tests
1. **Définition :** du code qui vérifie automatiquement que le code fait ce qu'on attend.
2. **Pourquoi :** changer le code sans peur de casser (régressions).
3. **Problème :** tester à la main 100 parcours après chaque modification est impossible.
4. **Fonctionnement :** pyramide — beaucoup de **tests unitaires** (rapides, une classe isolée, dépendances *mockées*), des **tests d'intégration** (vraie base MySQL dans Docker via Testcontainers, vrais filtres de sécurité via MockMvc), quelques **E2E** (vrai navigateur, Playwright).
5. **Syntaxe :** JUnit `@Test void name() { assertThat(x).isEqualTo(y); }` · Mockito `when(repo.find()).thenReturn(…)` · Vitest `it('…', () => expect(x).toBe(y))` · Playwright `await expect(page.locator('h1')).toHaveText('…')`.
6. **Exemple :** tester `add(2, 3) == 5`, puis le cas limite `add(Integer.MAX_VALUE, 1)`.
7. **Dans StageFlow :** 64 tests unitaires + 31 d'intégration (backend), 35 Vitest, 28 Playwright avec axe (accessibilité) ; JaCoCo pour la couverture ; tests de **concurrence** (8 threads), de **régression** (bug de session), d'**IDOR**.
8. **Fichiers :** `backend/src/test/java/**`, `frontend/src/**/*.spec.ts`, `e2e/tests/*.spec.ts`, `docs/TESTING.md`.
9. **Interactions :** CI exécute tout à chaque push ; un test rouge bloque la fusion.
10. **Erreurs :** tester l'implémentation au lieu du comportement ; tests dépendants de l'ordre ou de l'heure (StageFlow injecte un `Clock`) ; attendre avec `sleep` au lieu d'`expect` qui réessaie.
11. **Bonnes pratiques :** un test = un comportement, noms parlants, données uniques par test (`uniqueEmail`), tester les bornes et les erreurs.
12. **Entretien :** unitaire vs intégration vs E2E ? qu'est-ce qu'un mock ? pourquoi Testcontainers plutôt que H2 ?
13. **Exercice :** écris un test qui prouve qu'un CV qui dit « k8s » est compris comme Kubernetes.
14. **Correction :** `assertThat(index.find("Déploiement sur k8s").values()).containsExactly("Kubernetes");` avec un `SkillIndex.build(Map.of(1L,"Kubernetes"), Map.of("k8s",1L))` — voir `TextAndSkillIndexTest`. H2 n'aurait pas testé les vraies contraintes, les `CHECK`, le `FOR UPDATE` ni le dialecte MySQL : d'où Testcontainers.

### 4.2 Docker
1. **Définition :** empaqueter une application et ses dépendances dans une **image**, exécutée comme un **conteneur** isolé.
2. **Pourquoi :** « ça marche sur ma machine » → ça marche partout pareil.
3. **Problème :** installer Java 25, MySQL 8.4, Nginx… à la bonne version sur chaque machine.
4. **Fonctionnement :** une image = couches de système de fichiers ; un conteneur = processus isolé (namespaces, cgroups) ; Compose démarre plusieurs conteneurs, réseaux et volumes.
5. **Syntaxe :** `FROM`, `COPY`, `RUN`, `USER`, `EXPOSE`, `HEALTHCHECK`, `ENTRYPOINT` ; *multi-stage build* (compiler dans une image, exécuter dans une autre plus petite).
6. **Exemple :** `docker run -p 8080:80 nginx` puis http://localhost:8080.
7. **Dans StageFlow :** builds multi-étapes (Maven → JRE ; Node → Nginx), utilisateurs **non-root** (uid 10001 / 101), healthchecks (backend via bash `/dev/tcp`, sans curl), `docker-compose.yml` (dev : MySQL, Mailpit, backend, frontend) et `docker-compose.prod.yml` (Caddy HTTPS, réseau interne, lecture seule, monitoring optionnel).
8. **Fichiers :** `backend/Dockerfile`, `frontend/Dockerfile`, `frontend/nginx.conf`, `docker-compose*.yml`, `deploy/*`, `scripts/backup.*`.
9. **Interactions :** Nginx sert l'Angular compilé et relaie `/api` au backend ; le backend parle à MySQL par le réseau Docker (`mysql:3306`).
10. **Erreurs :** conteneur root ; secrets dans l'image ; `latest` ; healthcheck qui appelle un port fermé (bug réel corrigé en 1.1 : l'Actuator a déménagé sur 9091) ; données sans volume (perdues).
11. **Bonnes pratiques :** versions exactes, non-root, `.dockerignore`, volumes pour les données, un processus par conteneur.
12. **Entretien :** image vs conteneur ? volume vs bind mount ? pourquoi multi-stage ?
13. **Exercice (Windows) :** démarre la stack et retrouve l'e-mail de vérification.
14. **Correction :** `copy .env.example .env` puis `docker compose up --build` ; crée un compte sur http://localhost:8081 ; ouvre http://localhost:8025 (Mailpit) : l'e-mail « Confirm your StageFlow e-mail address » contient le lien.

### 4.3 CI/CD
1. **Définition :** *Continuous Integration* : construire et tester automatiquement chaque modification ; *Continuous Delivery* : produire automatiquement un livrable déployable.
2. **Pourquoi :** détecter les problèmes en minutes, pas en semaines.
3. **Problème :** « j'ai oublié de lancer les tests avant de pousser ».
4. **Fonctionnement :** GitHub Actions lit `.github/workflows/*.yml` ; chaque *job* tourne sur une machine neuve ; les *steps* exécutent des commandes ou des *actions*.
5. **Syntaxe :** `on: [push, pull_request]`, `jobs: backend: runs-on: ubuntu-latest, steps: - uses: actions/checkout@v7 - run: mvn -B verify`.
6. **Exemple :** un workflow qui lance `npm test` à chaque pull request.
7. **Dans StageFlow :** jobs backend (tests + JaCoCo), frontend (build strict + tests + couverture), scan de dépendances (npm audit + Trivy, action épinglée par SHA), E2E (images Docker → `compose up --wait` → Playwright), artefacts en cas d'échec ; CodeQL à part. **Pas encore exécuté sur GitHub** (dépôt non poussé).
8. **Fichiers :** `.github/workflows/ci.yml`, `.github/workflows/codeql.yml`.
9. **Interactions :** CI réutilise exactement les commandes de `docs/TESTING.md` et le compose de dev.
10. **Erreurs :** secrets en clair dans le YAML ; actions tierces non épinglées ; CI qui « passe » parce qu'aucun test ne tourne.
11. **Bonnes pratiques :** même commande en local et en CI, cache des dépendances, `permissions: contents: read`, rapports en artefacts.
12. **Entretien :** CI vs CD ? comment sécuriser un pipeline (supply chain) ?
13. **Exercice :** ajoute un job qui échoue si le build Angular dépasse le budget.
14. **Correction :** les budgets sont déjà dans `angular.json` (`maximumError: 1.2MB`) : `npx ng build --configuration production` échoue s'il est dépassé ; le job frontend le fait déjà.

### 4.4 Architecture logicielle
1. **Définition :** l'organisation des grandes parties du système et de leurs dépendances, et les **décisions** qui la justifient.
2. **Pourquoi :** garder le système compréhensible et modifiable quand il grandit.
3. **Problème :** le « plat de spaghettis » où tout dépend de tout.
4. **Fonctionnement :** StageFlow = 3 tiers (Angular / Spring Boot / MySQL) et un **monolithe modulaire** : un seul déployable, découpé **par fonctionnalité** (`auth`, `application`, `matching`…), couches internes Controller → Service → Repository → Entity.
5. **Syntaxe :** conventions de paquets ; ADR (Architecture Decision Records) pour tracer les choix.
6. **Exemple :** une boutique : modules `catalog`, `cart`, `orders`, `payments`.
7. **Dans StageFlow :** 27 ADR (`docs/DECISIONS.md`) : pourquoi un monolithe, SSE plutôt que WebSocket, outbox, throttling en base, i18n runtime, pas de NgRx, Smart Match local…
8. **Fichiers :** `docs/architecture/ARCHITECTURE.md`, `docs/DECISIONS.md`, `docs/uml/UML.md`.
9. **Interactions :** les modules communiquent par appels de services (vers le bas) et par **événements** (`RealtimeEvents`) pour les effets après commit.
10. **Erreurs :** microservices trop tôt ; dépendances circulaires entre modules ; décisions non écrites.
11. **Bonnes pratiques :** frontières claires, une décision = un ADR (contexte, options, choix, conséquences), simplicité d'abord.
12. **Entretien :** monolithe modulaire vs microservices ? qu'est-ce qu'un ADR ? comment passer à plusieurs instances ?
13. **Exercice :** que faudrait-il changer pour lancer 2 instances du backend ?
14. **Correction :** (1) SSE : un utilisateur connecté à l'instance A ne reçoit pas un événement produit par B → diffuser par Redis pub/sub ou MySQL ; (2) outbox : deux dispatchers peuvent prendre le même e-mail → `SELECT … FOR UPDATE SKIP LOCKED` ; (3) caches par instance (dictionnaire, corpus) : acceptables (données dérivées, TTL) ; (4) throttling : déjà en base ✔ ; (5) sessions : déjà dans les cookies + base ✔.

---

## 5. Matrice compétences → fichiers

| Compétence | Où la voir dans StageFlow | Test qui la prouve |
|---|---|---|
| Java records, enums, streams | `be/application/ApplicationDtos.java`, `be/application/ApplicationStatus.java`, `be/matching/MatchingService.java` | `ApplicationStatusTest` |
| TypeScript strict, types d'union | `fe/core/api/models.ts`, `fe/i18n/en.ts` | build `ng build` (strictTemplates) |
| REST, codes HTTP, Problem Details | `be/*/…Controller.java`, `be/shared/exception/GlobalExceptionHandler.java` | `ApiIntegrationTest` |
| IoC / DI par constructeur | tous les `@Service` ; `be/config/TimeConfig.java` | `LoginAttemptServiceTest` (mocks + Clock) |
| Spring MVC, validation | `be/application/ApplicationController.java`, `be/auth/AuthDtos.java` | `ApiIntegrationTest.cannotSelfRegisterAsAdmin…` |
| Spring Data JPA (derived, @Query, Specification, @Lock, upsert) | `be/internship/OfferSpecifications.java`, `be/auth/RefreshTokenRepository.java`, `be/security/LoginThrottleRepository.java` | `RefreshTokenConcurrencyIntegrationTest` |
| Hibernate, invariants d'entité | `be/application/Application.java`, `be/internship/InternshipOffer.java` | `OfferStatusTest` |
| Flyway, migrations additives | `backend/src/main/resources/db/migration/V1…V6` | Testcontainers (toutes les migrations à chaque run) + test de montée 1.0 → 1.1 (`docs/database`) |
| Spring Security (2 chaînes, rôles, CSRF, IDOR) | `be/security/SecurityConfig.java` | `AccessControlIntegrationTest`, `TeamIntegrationTest` |
| JWT + refresh rotation | `be/security/JwtService.java`, `be/auth/AuthService.java` | `RefreshTokenConcurrencyIntegrationTest`, `AuthFlowIntegrationTest` |
| Transactions, REQUIRES_NEW, AFTER_COMMIT, outbox | `be/application/StudentApplicationService.java`, `be/mail/*`, `be/realtime/RealtimeListener.java` | `NotificationIntegrationTest`, `EmailDispatcherTest` |
| DTO séparés par audience | `be/application/ApplicationDtos.java`, `be/interview/InterviewDtos.java` | `RecruitmentPipelineIntegrationTest.privateNotes…` |
| Jobs planifiés, idempotence | `be/interview/InterviewReminderJob.java`, `be/matching/WeeklyDigestJob.java` | `SmartMatchIntegrationTest` (digest ×2 = 1 e-mail) |
| SSE (temps réel) | `be/realtime/*`, `fe/core/realtime/realtime.service.ts` | E2E `realtime-team.spec.ts` |
| Algorithmique / IA explicable (TF-IDF, cosinus) | `be/matching/text/*`, `be/matching/HybridMatcher.java` | `TfIdfTest`, `HybridMatcherTest`, `SmartMatchIntegrationTest` |
| Angular components, inputs/outputs | `fe/shared/*.component.ts` | `error-state.component.spec.ts` |
| Data binding, directives, control flow | `fe/shared/match-panel.component.html`, `fe/features/recruiter/pipeline.component.html` | E2E `stageflow.spec.ts` (Kanban) |
| Pipes | `fe/shared/time-ago.pipe.ts`, `fe/i18n/i18n.ts` | `i18n.spec.ts` |
| Routing, lazy loading, open-redirect | `fe/app.routes.ts`, `fe/core/auth/session-policy.ts` | `session-policy.spec.ts` |
| Services & stores | `fe/core/api/*.ts`, `fe/core/auth/auth.store.ts` | `auth.interceptor.spec.ts` |
| Observables / RxJS (debounce, switchMap, shareReplay) | `fe/features/public/explore.component.ts`, `fe/core/auth/auth.store.ts` | `auth.interceptor.spec.ts` (refresh partagé) |
| Signals, zoneless | `fe/core/api/notifications.store.ts`, `fe/shared/async-state.ts` | `async-state.spec.ts` |
| Reactive forms, validateurs sync/async | `fe/features/auth/register.component.ts`, `fe/features/auth/password-validators.ts` | `password-validators.spec.ts` |
| Guards | `fe/core/auth/role.guard.ts` | `role.guard.spec.ts` |
| Interceptors | `fe/core/auth/auth.interceptor.ts`, `fe/core/auth/csrf.interceptor.ts` | `auth.interceptor.spec.ts`, `csrf.interceptor.spec.ts` |
| i18n + RTL | `fe/i18n/*`, `fe/layouts/*` (propriétés CSS logiques) | `i18n.spec.ts`, E2E `a11y-responsive.spec.ts` |
| Accessibilité WCAG 2.2 AA | tokens de contraste `frontend/src/styles.scss`, menu clavier du Kanban | E2E axe sur 13 pages (clair/sombre) |
| Tests (unit, intégration, E2E) | `backend/src/test`, `frontend/src/**/*.spec.ts`, `e2e/tests` | — |
| Docker, Compose, Nginx, Caddy | `*/Dockerfile`, `docker-compose*.yml`, `frontend/nginx.conf`, `deploy/Caddyfile` | job CI `e2e` (stack complète) |
| CI/CD, supply chain | `.github/workflows/*.yml` | (à exécuter sur GitHub) |
| Sauvegarde / restauration | `scripts/backup.*`, `scripts/restore.*` | test manuel documenté (`docs/DEPLOYMENT.md`) |
| Architecture & décisions | `docs/architecture/ARCHITECTURE.md`, `docs/DECISIONS.md`, `docs/uml/UML.md` | — |
