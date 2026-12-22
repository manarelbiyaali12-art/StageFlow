# Guide d'apprentissage — Reconstruire StageFlow soi-même

> Ce dépôt est la **version de référence** (la "correction"). Le but n'est pas de la copier-coller :
> pour chaque leçon, tu écris le code toi-même dans un **nouveau projet** (`stageflow-mine/`), puis tu compares avec la référence.
> Règle d'or : *je lis → je comprends → je ferme la référence → j'écris → je teste → je compare.*
> (Bالدارجة : ما تنسخيش. قري، فهمي، سدّي الكود، كتبي بيديك، ومن بعد قارني.)

Chaque leçon suit le même format :
**🎯 Objectif · ❓ Pourquoi · 📚 Concepts · 📁 Fichiers · 💻 Commandes (PowerShell) · 🧠 Réflexion avant le code · 🔍 Référence à étudier · ✅ Test · 🐞 Erreurs fréquentes · 🏁 Compétences**

> 📘 **Nouveau (1.1.0) :** [LEARNING_GUIDE_CONCEPTS.md](LEARNING_GUIDE_CONCEPTS.md) explique les 28 concepts (Java → architecture) en 14 points chacun,
> le **parcours complet d'une requête ligne par ligne** et la **matrice compétences → fichiers**. Les leçons 1.1 sont à la fin de ce fichier.

---

## Phase 4 — Préparer l'environnement (Windows)

### Leçon 4.1 — Installer et VÉRIFIER les outils
💻 Ouvre **PowerShell** (pas en admin) et vérifie chaque outil :

```powershell
java -version        # attendu : 25.x (Temurin 25 LTS — https://adoptium.net)
mvn -v               # optionnel : le projet peut utiliser le wrapper / IntelliJ
node -v              # attendu : v24.x (LTS) — Angular 22 accepte aussi >= 22.22.3
npm -v
git --version
docker --version     # Docker Desktop (pour MySQL et Testcontainers)
```

```powershell
npm install -g @angular/cli@22
ng version
```

🐞 *`java` n'est pas reconnu* → la variable `PATH` ne contient pas `...\jdk-25\bin`. Rouvre PowerShell après l'installation.
🐞 *`ng` n'est pas reconnu* → `npm config get prefix` doit être dans le `PATH`, ou utilise `npx ng`.

### Leçon 4.2 — Lancer MySQL avec Docker (ou MySQL installé localement)

```powershell
docker run -d --name sf-mysql -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=stageflow `
  -e MYSQL_USER=stageflow -e MYSQL_PASSWORD=stageflow -p 3306:3306 mysql:8.4
```

Connecte **MySQL Workbench** : host `127.0.0.1`, port `3306`, user `stageflow`, password `stageflow`.
🐞 *Port 3306 déjà utilisé* → un MySQL local tourne déjà : utilise `-p 3307:3306` et mets `DB_URL=jdbc:mysql://localhost:3307/stageflow`.

---

## Phase 5 — Spring Boot pas à pas

### Leçon 5.1 — Le projet et le point d'entrée
🎯 Créer le squelette Maven et démarrer un serveur.
📁 `backend/pom.xml`, `backend/src/main/java/dev/stageflow/StageFlowApplication.java`, `application.yml`
💻 Génère le projet sur https://start.spring.io (Maven, Java 25, Spring Boot 4.2.x, dépendances : *Spring Web MVC, Spring Data JPA, Validation, Security, OAuth2 Resource Server, Flyway, MySQL Driver, Actuator*), ou copie le `pom.xml` de référence **en le lisant ligne par ligne**.

📚 `@SpringBootApplication` = 3 annotations en une :
- `@Configuration` : la classe peut déclarer des beans (`@Bean`).
- `@EnableAutoConfiguration` : Spring regarde le classpath (ex. présence de `spring-webmvc` + Tomcat) et configure automatiquement un serveur web, Jackson, un `DataSource`, etc.
- `@ComponentScan` : Spring parcourt le package `dev.stageflow` **et ses sous-packages** pour trouver les classes annotées `@Component/@Service/@Repository/@RestController` et les instancier (= **beans**) dans le **conteneur IoC**.

> 🧠 *IoC (Inversion of Control)* : ce n'est plus toi qui fais `new UserService(new UserRepository(...))`. Tu **déclares** tes classes ; Spring les crée, les relie (injection de dépendances) et gère leur cycle de vie.
> Analogie : tu es le chef d'orchestre qui écrit la partition ; Spring est le régisseur qui place les musiciens.

✅ `mvn spring-boot:run` (ou ▶ dans IntelliJ) → le log affiche `Tomcat started on port 8080`.
🐞 *`Failed to configure a DataSource`* → la dépendance JPA est là mais MySQL n'est pas configuré/joignable : vérifie `spring.datasource.*` et que le conteneur tourne.

### Leçon 5.2 — Le schéma avec Flyway
🎯 Créer les tables **avant** les entités.
📁 `src/main/resources/db/migration/V1__init_schema.sql`
🧠 Avant d'écrire, dessine sur papier : `users`, `companies`, `internship_offers`, `applications`. Pour chaque relation, pose les deux phrases ("une offre appartient à **une** entreprise", "une entreprise publie **plusieurs** offres") → la FK va du côté "plusieurs".
🔍 Étudie dans la référence : la contrainte `uk_applications_offer_student` (règle "pas de doublon") et les `CHECK` sur les statuts.
✅ Au démarrage : `Successfully applied 1 migration`. Dans Workbench : table `flyway_schema_history`.
🐞 *`Validate failed: Migration checksum mismatch`* → tu as modifié un fichier déjà appliqué. En dev : supprime la base et recommence. **Règle : on ne modifie jamais une migration appliquée, on en crée une nouvelle (V3__...).**

### Leçon 5.3 — Première entité JPA : `User`
📁 `user/User.java`, `user/Role.java`, `user/UserRepository.java`
📚 Annotations :
- `@Entity` : Hibernate gère cette classe ; une instance = une ligne. Il lui faut un constructeur sans argument (`protected User() {}`) pour la recréer à partir d'une ligne SQL.
- `@Table(name = "users")` : le nom exact de la table (`user` est un mot réservé dans certains SGBD).
- `@Id @GeneratedValue(strategy = IDENTITY)` : clé primaire générée par `AUTO_INCREMENT` de MySQL.
- `@Column(nullable = false, unique = true)` : documente la contrainte (la vraie contrainte est dans le SQL Flyway).
- `@Enumerated(EnumType.STRING)` : stocke `"STUDENT"` et non `0` → réordonner l'enum ne corrompt pas les données.
- `@PrePersist / @PreUpdate` : callbacks appelés par Hibernate juste avant l'INSERT/UPDATE (dates de création/modification).

`UserRepository extends JpaRepository<User, Long>` : **aucune implémentation à écrire**. Au démarrage, Spring Data crée un *proxy* qui implémente `save`, `findById`, `findAll`... et **déduit les requêtes du nom des méthodes** : `findByEmailIgnoreCase` → `SELECT ... WHERE lower(email) = lower(?)`.

✅ Démarrage OK = `ddl-auto: validate` a confirmé que l'entité et la table correspondent.
🐞 *`Schema validation: wrong column type ... found [tinyint], expecting [integer]`* → le type SQL ne correspond pas au type Java (on l'a rencontré : solution = `INT` en SQL pour un `int` Java).

### Leçon 5.4 — Couches Controller → Service → Repository + DTO
🎯 Exposer `GET /api/v1/internships` (recherche publique).
📁 `internship/InternshipController.java`, `InternshipQueryService.java`, `OfferDtos.java`, `OfferSpecifications.java`
📚
- `@RestController` = `@Controller` + `@ResponseBody` : la valeur retournée est **sérialisée en JSON** par Jackson (au lieu d'être un nom de vue HTML). Spring détecte la classe au scan, crée le bean, et `RequestMappingHandlerMapping` enregistre chaque méthode annotée `@GetMapping("...")` dans une table *URL + méthode HTTP → méthode Java*. Quand une requête arrive, le `DispatcherServlet` cherche la bonne méthode, convertit les paramètres (`@RequestParam`, `@PathVariable`, `@RequestBody`), l'appelle, puis convertit le résultat en JSON.
- `@Service` : un `@Component` qui porte la logique métier (sémantique + lisibilité).
- `@Transactional(readOnly = true)` : Spring entoure la méthode d'un **proxy** qui ouvre une transaction avant et la ferme après (commit, ou rollback si une `RuntimeException` sort).
- **DTO (record)** : on ne renvoie jamais l'entité (risques : fuite du hash de mot de passe, boucles JSON infinies, `LazyInitializationException`, couplage API ↔ schéma).
- **Specification (Criteria API)** : chaque filtre non nul ajoute un `Predicate` → SQL dynamique **paramétré** (pas d'injection SQL).

💻 Test Postman : `GET http://localhost:8080/api/v1/internships?q=angular&page=0&size=5` → JSON paginé `{content, page, size, totalElements, totalPages}`.
🐞 *`No converter for [class ...]`* → ton DTO n'a pas d'accesseurs (utilise un `record`).
🐞 *N+1* : active `SQL_LOG_LEVEL=debug` et compte les SELECT ; la référence utilise `@EntityGraph(attributePaths = {"company", "category"})`.

### Leçon 5.5 — Validation et erreurs propres
📁 `shared/exception/*`, records avec `@NotBlank`, `@Size`, `@Email`, `@Future`...
📚 `@Valid` sur `@RequestBody` → si une contrainte échoue, Spring lève `MethodArgumentNotValidException` **avant** d'appeler ton code. `@RestControllerAdvice` intercepte les exceptions de **tous** les contrôleurs et les transforme en **Problem Details** (RFC 9457) : `type, title, status, detail, code, errors`.
✅ `POST /api/v1/auth/register` avec un email invalide → `400` + `errors.email`.

### Leçon 5.6 — Règles métier dans les entités (machines à états)
📁 `internship/OfferStatus.java`, `application/ApplicationStatus.java`, `Application.transitionTo(...)`
🧠 Écris d'abord le tableau des transitions (diagramme d'états dans `docs/uml/UML.md`), puis le `switch`.
✅ Lance `ApplicationStatusTest` et `OfferStatusTest` (JUnit 6, AssertJ). Ajoute toi-même un test : "un recruteur ne peut pas passer de REJECTED à ACCEPTED".

---

## Phase 6 — Angular pas à pas

### Leçon 6.1 — Projet, structure et proxy
```powershell
ng new frontend --style=scss --routing --ssr=false
cd frontend
npm install @angular/cdk@22 @lucide/angular lucide echarts@6 ngx-echarts@22
```
📁 `proxy.conf.json` : redirige `/api` vers `http://localhost:8080` → même origine pour le navigateur ⇒ cookies et CSRF fonctionnent sans CORS.
📚 Un **composant standalone** = classe TypeScript + décorateur `@Component({ selector, imports, template, styles })`. Le décorateur donne à Angular les **métadonnées** pour compiler le template en instructions DOM (compilation AOT).

### Leçon 6.2 — Signals, templates et control flow
📁 `shared/score-ring.component.ts` (petit, parfait pour commencer)
📚 `input.required<number>()` (input signal), `computed(() => ...)` (valeur dérivée mise en cache, recalculée seulement si une dépendance change), `@if / @for / @switch` (nouveau control flow), `[attr.x]` (binding d'attribut), `(click)` (event binding), `{{ }}` (interpolation, échappée → protection XSS).
> 🧠 *Signal vs Observable* : un signal **a toujours une valeur** (état synchrone) ; un Observable est un **flux** d'événements dans le temps (requêtes HTTP, frappes clavier). On combine les deux avec `toSignal` / `toObservable`.

### Leçon 6.3 — Services, HttpClient et injection de dépendances
📁 `core/api/internships.api.ts`, `core/api/models.ts`
📚 `@Injectable({ providedIn: 'root' })` = un **singleton** pour toute l'application. `inject(HttpClient)` récupère la dépendance depuis l'injecteur. `http.get<Page<OfferCard>>(...)` retourne un **Observable froid** : rien ne part tant qu'on ne `subscribe` pas.

### Leçon 6.4 — Routing, lazy loading, guards
📁 `app.routes.ts`, `core/auth/role.guard.ts`
📚 `loadComponent: () => import(...)` → un fichier JS séparé téléchargé seulement à la visite. `withComponentInputBinding()` → `:id` arrive directement dans `input()` du composant. Le guard **améliore l'UX** ; la sécurité réelle est côté Spring.

### Leçon 6.5 — Reactive Forms typés
📁 `features/auth/register.component.ts`
📚 `NonNullableFormBuilder.group({...})`, validateurs (`Validators.required`, validateur custom `strongPassword`), `markAllAsTouched()`, affichage des erreurs seulement quand le champ est *touched*.

### Leçon 6.6 — RxJS utile : la recherche avec debounce
📁 `features/public/explore.component.ts`, `shared/command-palette.component.ts`
📚 `debounceTime(300)` (attendre que l'utilisateur arrête de taper), `distinctUntilChanged()` (ignorer la même valeur), `switchMap` (annuler la requête précédente si une nouvelle arrive → pas de résultats dans le désordre).

---

## Phase 7 — Le premier flux complet (MySQL → Spring → Angular)
Reproduis seulement : table `internship_offers` + entité + repository + `GET /api/v1/internships` + page Angular qui affiche les cartes.
✅ Tu vois les offres dans le navigateur, tu vois la requête dans **F12 → Network** (statut 200, réponse JSON) et le SELECT dans les logs (avec `SQL_LOG_LEVEL=debug`).

---

## Phase 9 — Sécurité (la partie la plus importante en entretien)

### Leçon 9.1 — BCrypt et inscription
📁 `security/SecurityConfig.java` (`PasswordEncoder`), `auth/AuthService.register`
📚 BCrypt = hachage **lent**, **salé**, **adaptatif** (coût 12). On ne "décrypte" jamais un mot de passe : on compare `encoder.matches(raw, hash)`.

### Leçon 9.2 — JWT dans des cookies HttpOnly
📁 `security/JwtService.java`, `AuthCookies.java`, `CookieBearerTokenResolver.java`, `AuthUserConverter.java`
📚 Un JWT = `header.payload.signature` en Base64URL. **Signé, pas chiffré** : tout le monde peut lire le payload, personne ne peut le modifier sans la clé. Avantage : vérifiable sans requête BD. Limite : non révocable avant expiration ⇒ durée courte (15 min) + refresh token révocable stocké (haché) en BD.
- *Authentification* = "qui es-tu ?" (401 si inconnu). *Autorisation* = "as-tu le droit ?" (403 / 404).
- **HttpOnly** : JavaScript ne peut pas lire le cookie ⇒ une faille XSS ne peut pas voler le token.
- Comme le navigateur envoie le cookie automatiquement, il faut une protection **CSRF** : cookie `XSRF-TOKEN` lisible + en-tête `X-XSRF-TOKEN` (Angular le fait tout seul).

### Leçon 9.3 — Refresh token avec rotation et détection de réutilisation
📁 `auth/AuthService.refresh`, `auth/RefreshToken.java`
🧠 Si un refresh token **déjà utilisé** revient, quelqu'un l'a volé : on révoque **toute la famille** (tous les tokens issus de la même connexion).

### Leçon 9.4 — Interceptor Angular
📁 `core/auth/auth.interceptor.ts` + son test `auth.interceptor.spec.ts`
📚 Sur un `401`, l'intercepteur appelle `/auth/refresh` **une seule fois** (`shareReplay`) puis rejoue la requête.

### Leçon 9.5 — Autorisation au niveau des ressources
📁 `company/RecruiterContext.java`, `RecruiterOfferService.owned`, `RecruiterApplicationService.owned`
✅ Le test d'intégration `ApiIntegrationTest` prouve : autre entreprise ⇒ 404, étudiant sur endpoint recruteur ⇒ 403, doublon ⇒ 409, transition illégale ⇒ 422.

---

## Phases 10 → 15 — Fonctionnalités (ordre conseillé)
1. Profil étudiant + compétences + upload PDF (`student/*`, `features/student/profile*`) — **Leçon clé : `MultipartFile`, vérification des magic bytes, stockage hors dossier public.**
2. Offres côté recruteur + cycle de vie (`RecruiterOfferService`, `offer-editor.component.ts`).
3. Candidature (`StudentApplicationService.apply`) — **transaction** : candidature + historique + notifications.
4. Pipeline Kanban (`pipeline.component.ts`) — **CDK DragDrop**, `cdkDropListEnterPredicate`, mise à jour optimiste + rollback.
5. Entretiens + calendrier (`InterviewService`, `calendar.component.ts`).
6. Smart Match (`MatchingEngine` + `MatchingEngineTest`) — fonction **pure** ⇒ facile à tester.
7. Messagerie, notifications, favoris, analytics, admin.

## Phase 16 — Tests
```powershell
cd backend;  mvn test              # 23 tests dont un test d'intégration avec MySQL dans Docker (Testcontainers)
cd frontend; npx ng test --watch=false   # 9 tests Vitest
cd e2e;      npm install; npx playwright install chromium; npm test   # 9 tests E2E (stack lancée + base fraîche)
```
📚 **AAA** : *Arrange* (préparer), *Act* (agir), *Assert* (vérifier). Unitaire = une classe isolée (Mockito pour les dépendances). Intégration = vrai contexte Spring + vraie base. E2E = vrai navigateur.

## Phase 18 — Docker & CI
```powershell
copy .env.example .env      # puis mets un vrai JWT_SECRET
docker compose up --build   # http://localhost:8081
```
La CI (`.github/workflows/ci.yml`) lance les tests backend (avec Testcontainers), les tests frontend, le build de production et le build des images Docker à chaque push.

---

## Questions d'entretien (avec la réponse dans le code)
1. Pourquoi un DTO ? → `OfferDtos`, `ADR` dans `DECISIONS.md`.
2. Différence 401 / 403 / 404 dans StageFlow ? → `docs/api/API_DOCUMENTATION.md`.
3. Comment empêchez-vous une candidature en double, même avec deux clics simultanés ? → service + `UNIQUE(offer_id, student_profile_id)` + `GlobalExceptionHandler` (409).
4. Pourquoi des cookies HttpOnly plutôt que le localStorage ? → ADR-003.
5. Qu'est-ce que le problème N+1 et comment l'évitez-vous ? → `@EntityGraph`, `default_batch_fetch_size`.
6. Pourquoi `open-in-view: false` ? → forcer la construction des DTO dans la transaction du service.
7. Pourquoi votre "Smart Match" n'est-il pas de l'IA ? → ADR-009 + `MatchingEngine` (poids explicites, testables, sans biais sensibles).
8. Observable vs Promise ? → un Observable peut émettre plusieurs valeurs, est paresseux et annulable (`switchMap` dans la recherche).
9. Comment fonctionne le drag & drop avec rollback ? → `PipelineComponent.moveCard`.
10. Que se passe-t-il quand on clique sur *Postuler* ? → `docs/architecture/ARCHITECTURE.md` §5 et le diagramme de séquence 3.1.

---

## Leçons StageFlow 1.1.0 (à faire après la Phase 16)

### Leçon 1.1-A — Vérification d'e-mail et mot de passe oublié
🎯 Bloquer la connexion tant que l'e-mail n'est pas vérifié ; permettre une réinitialisation sûre.
❓ Un faux e-mail = un compte inutilisable ; un lien de reset rejouable = un compte volé.
📚 Jeton aléatoire 256 bits, stockage du **hash** seulement, consommation atomique (`UPDATE … WHERE used_at IS NULL`), réponses génériques (pas d'énumération).
📁 `V3__security_hardening.sql`, `be/auth/UserTokenService.java`, `be/auth/AuthService.java`, `fe/features/auth/account-pages.ts`.
💻 `docker compose up -d mysql mailpit` puis ouvre http://localhost:8025 pour lire les e-mails.
🧠 Avant de coder : que se passe-t-il si l'utilisateur clique deux fois sur le lien ? si deux onglets valident en même temps ?
✅ `AuthFlowIntegrationTest`, E2E `account.spec.ts`.
🐞 `@Modifying(clearAutomatically = true)` détache les entités : recharge l'utilisateur après `markUsed` (bug réel trouvé par le test).
🏁 Sécurité des jetons, transactions, tests d'intégration.

### Leçon 1.1-B — Rotation des refresh tokens sous concurrence
🎯 Deux onglets qui rafraîchissent en même temps ne doivent pas déconnecter l'utilisateur ; un vrai vol doit être détecté.
📚 `SELECT … FOR UPDATE`, MVCC/REPEATABLE READ, fenêtre de grâce, famille de jetons (ADR-015).
📁 `be/auth/RefreshTokenRepository.java`, `be/auth/AuthService.refresh`.
✅ `RefreshTokenConcurrencyIntegrationTest` (8 threads) — lance-le, puis enlève le `FOR UPDATE` et observe l'échec.
🏁 Concurrence en base de données, raisonnement sur les courses.

### Leçon 1.1-C — Outbox et e-mails fiables
🎯 Jamais d'e-mail pour une action annulée, jamais d'e-mail perdu si SMTP tombe.
📁 `V4__…sql`, `be/mail/EmailOutboxService.java`, `be/mail/EmailDispatcher.java`.
✅ `EmailDispatcherTest` (retries 1/5/30/120 min), `NotificationIntegrationTest`.
🏁 Patterns d'intégration, idempotence (`dedup_key`).

### Leçon 1.1-D — Temps réel avec SSE
🎯 La cloche de notifications se met à jour sans recharger.
📚 `SseEmitter`, `EventSource`, `@TransactionalEventListener(AFTER_COMMIT)`, `proxy_buffering off` (ADR-016).
📁 `be/realtime/*`, `fe/core/realtime/realtime.service.ts`, `frontend/nginx.conf`.
✅ E2E `realtime-team.spec.ts`.

### Leçon 1.1-E — Équipes de recrutement
🎯 Inviter un collègue, gérer les rôles, retirer l'accès immédiatement.
📁 `V5__…sql`, `be/company/InvitationService.java`, `fe/features/recruiter/team/*`.
✅ `TeamIntegrationTest`, E2E « owner invites a colleague ».
🐞 Oublier de révoquer les sessions d'un membre retiré : il garde l'accès 14 jours.

### Leçon 1.1-F — i18n EN/FR/AR et RTL
🎯 Changer de langue, y compris l'arabe de droite à gauche.
📚 Dictionnaires typés (traduction manquante = erreur de compilation), `LOCALE_ID`, propriétés CSS logiques (`margin-inline-start`), `dir="rtl"` (ADR-023).
📁 `fe/i18n/*`, `fe/layouts/*`.
✅ `i18n.spec.ts`, E2E RTL.
🐞 Texte anglais du serveur dans une page arabe : isole-le avec `lang="en" dir="ltr"` sinon la ponctuation se retrouve au mauvais endroit (bug réel corrigé).

### Leçon 1.1-G — Smart Match 2.0 (IA explicable, locale)
🎯 Comparer le texte du CV et celui de l'offre, sans service externe, avec une explication.
📚 Normalisation, dictionnaire de synonymes, TF-IDF, cosinus, percentile, score hybride 80/20 (docs/SMART_MATCH.md, ADR-025/026).
📁 `V6__smart_match_v2.sql`, `be/matching/text/*`, `be/matching/HybridMatcher.java`, `be/student/ResumeTextExtractor.java`.
🧠 Avant de coder : pourquoi le texte ne compte-t-il que pour 20 points ? pourquoi le recruteur ne voit-il pas ce score ?
✅ `TfIdfTest`, `HybridMatcherTest`, `SmartMatchIntegrationTest`, E2E `smart-match.spec.ts`.
🐞 Les étiquettes « fictional demo » rendaient tous les CV de démo similaires à toutes les offres : filtrer les mots de plateforme.
🏁 Algorithmique, évaluation honnête, équité.

### Leçon 1.1-H — Production : Docker durci, HTTPS, sauvegardes, CI
📁 `docker-compose.prod.yml`, `deploy/Caddyfile`, `scripts/backup.sh`, `.github/workflows/ci.yml`, [DEPLOYMENT.md](DEPLOYMENT.md).
✅ Démarre la stack de prod avec `DOMAIN=localhost`, vérifie la redirection HTTPS, fais une sauvegarde puis une restauration.
🏁 DevOps : conteneurs non-root, réseaux internes, secrets, supervision, retour arrière.
