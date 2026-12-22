> **RC3 CONSOLIDÉE — NO-GO production.** Consulter [CONSOLIDATION_STATUS.md](CONSOLIDATION_STATUS.md) et [docs/RC3_CONSOLIDATION.md](docs/RC3_CONSOLIDATION.md). Les informations ci-dessous relatives aux versions précédentes sont historiques.

# StageFlow 3.0 — Checkpoint RC3-wip (base : RC2, statut : Release Candidate, NO-GO production)

Base unique : STAGEFLOW_3_0_AI_RECRUITMENT_INTELLIGENCE_RC2.zip. Migrations V1–V8 inchangées.

## Preuves obtenues (preuves dans deliverables/validation/rc3/)
| Contrôle | Résultat | Où |
|---|---|---|
| Frontend `npm ci`, `tsc --noEmit`, `ng build` prod, `ng test` | OK ; 49 tests OK (Node 22.23 ici ; le projet vise Node 24) | rc3/*.log |
| Budget CSS landing (8 kB -> 8,84 kB compilé) | Avertissement levé en relevant `anyComponentStyle` warning de 8 kB à 10 kB (erreur à 16 kB inchangée) après fusion de règles dupliquées (-150 octets). Contenu réel, pas de contournement des tests | angular.json |
| ai-engine Python | 19 tests OK ; benchmark 30 paires synthétiques : C27/C28 -> abstention (couverture 26/30) ; AP/AUC 1,0 NON significatifs | rc3/python_nlp_benchmark.json |
| Backend `mvn verify` (poste de l'utilisateur, Windows, JDK 25, Maven 3.10, Docker Desktop) | **139 tests, 4 échecs, 0 erreur** -> BUILD FAILURE. Compilation OK. Rapporté par captures d'écran, journaux complets non fournis | non archivé |

## Les 4 échecs backend (état)
1. `EmailDispatcherTest.sendsADueEmailAndMarksItSent` et `anSmtpFailureSchedulesARetryInsteadOfLosingTheEmail` : cause trouvée = test périmé (le mock `repo.claim()` renvoie 0 par défaut, le dispatcher ignore l'e-mail). Correctif écrit dans le test (stub `claim` = 1, nouveau test « claim perdu »). NON ré-exécuté.
2. `TeamIntegrationTest.ownersOfAnotherCompanyCannotTouchThisTeamAndRemovalEndsSessions` (ligne 64, attend 403 sur `/recruiter/offers` pour un membre retiré) : statut réel inconnu, rapport surefire complet nécessaire. Possible vrai défaut de contrôle d'accès : NON diagnostiqué.
3. 4e échec : inconnu (rapport surefire non reçu).

## Non validé / non réalisé
Étapes après `mvn verify` du script (npm Angular dans le script, Playwright E2E, Docker Compose), ClamAV/EICAR, MFA, SSR/SEO, embeddings, copilot, nouvelles vidéos, rapport 60–80 pages, PPT, Academy, déploiement. Les anciens médias sont historiques.

## Pour continuer
Envoyer deliverables de `backend/target/surefire-reports` (zip) puis relancer `verify-local.ps1`.
