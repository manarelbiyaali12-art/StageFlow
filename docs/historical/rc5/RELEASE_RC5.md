# StageFlow 3.0 — RC5 engineering release candidate

**NO-GO production ; à recetter sur Windows avant démonstration.** Base : Fusion Engineering Checkpoint (RC3 Consolidated + RC4 Stabilization OCR). Ce document supplante les statuts et scores historiques. Les anciennes vidéos et présentations sont conservées, pas présentées comme une nouvelle production.

## Quatre échecs historiques Surefire
Rapports utilisateur du 12 décembre 2026 : 139 tests, 135 réussis, 4 échecs. Ne pas confondre ces résultats historiques et la RC5.

| Test | Diagnostic | Correction RC5 |
|---|---|---|
| PrivacyLifecycleIntegrationTest.exportContainsMyDataAndNoSecrets | MySQL : `Connection is read-only. Queries leading to data modification are not allowed` lors de `insert into audit_logs` | `DataExportService.export` utilise une transaction d'écriture car `AuditService.log` y participe ; l'export et son audit restent atomiques. |
| PrivacyLifecycleIntegrationTest.exportNeverContainsAnotherUsersData (ancien test faussement rassurant) | Le test vérifiait seulement l'absence du mail d'un tiers, même si l'API retournait 500 | Exige HTTP 200, le format attendu, le mail de l'utilisateur courant et un audit DATA_EXPORTED ; l'autre mail doit rester absent. |
| TeamIntegrationTest.ownersOfAnotherCompanyCannotTouchThisTeamAndRemovalEndsSessions | 401 attendu après révocation d'une session, ancien test exigeait 403 | Correctif de Fusion conservé : 401 ancienne session, 403 session neuve sans membership. |
| EmailDispatcherTest.sendsADueEmailAndMarksItSent | Pas d'appel SMTP : mock de claim non initialisé | Correctif de Fusion conservé : simulateur de claim atomique retourne 1 ; test de contention conserve 0. |
| EmailDispatcherTest.anSmtpFailureSchedulesARetryInsteadOfLosingTheEmail | Tentatives à 0 au lieu de 1 : même problème de claim | Correctif de Fusion conservé ; retry et backoff testés dans Maven à relancer. |

Les quatre cas ont donc une correction de code ou de test identifiée, mais **aucun nouveau résultat Maven n'a été obtenu ici**. Pas de promesse de 139/139. Ne pas désactiver l'audit ou assouplir les contrôles d'accès pour faire passer les tests.

## Exécution actuelle
- `deliverables/validation/rc5/isolated-validation.log` : vérification complète `verify-fusion.sh`, sortie 0 ; 32 tests NLP/OCR/HTTP, 2 tests de l'adaptateur embeddings avec doublure, 34 assertions Java isolées et entraînement/export sur fixture synthétique. Le test de transport OCR → matching Python est inclus.
- Benchmark séquentiel de 300 offres synthétiques : médiane 71,66 ms, pas de test de charge réel.
- Java 21 / Python 3.13 ici ; JDK 25, Maven, Docker et environnement Node compatible requis pour la recette complète. Le corpus indépendant de recrutement et les poids Sentence Transformers restent absents. Les modules de scoring et Career Copilot restent explicables et ne prennent aucune décision de recrutement automatique.

## Windows / GitHub : prochaine recette obligatoire
Depuis STAGEFLOW, démarrer Docker Desktop et installer JDK 25, Maven et Node 24 compatible. Exécuter `powershell -ExecutionPolicy Bypass -File .\scripts\validation\collect-backend.ps1` pour la compilation Maven complète avec collecte automatique du résultat. Ensuite lancer `powershell -ExecutionPolicy Bypass -File .\verify-local.ps1` (Angular, intégration, E2E sur base jetable). Le workflow GitHub Actions existant couvre compilation et analyse de dépendances ; le pousser dans un dépôt privé, exécuter CI et vérifier les journaux avant de déclarer GO.

Pour une démonstration locale, `powershell -ExecutionPolicy Bypass -File .\start-local.ps1` ; voir START_HERE. Ne pas utiliser de données personnelles réelles. Les rapports Surefire historiques peuvent contenir des jetons/cookies de test : ils ne sont pas redistribués ici.

## Conditions encore ouvertes
MFA/Passkeys non intégrés ; pas de corpus indépendant ni de véritable modèle neural chargé ; pas de nouvel audit sécurité complet, Lighthouse, SSR complet ni déploiement public ; pas de nouveau rapport académique de 60–80 pages ou narration naturelle. Le dossier de fusion et PowerPoint existants restent dans deliverables. Ce statut n'autorise pas la production.
