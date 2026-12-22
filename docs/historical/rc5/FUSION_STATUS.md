> **RC5 — NO-GO production.** Lire [RELEASE_RC5.md](RELEASE_RC5.md) : diagnostics Surefire, correctifs et validation réexécutée. Les résultats ci-dessous sont historiques.

# StageFlow 3.0 — Fusion Engineering Checkpoint

**NO-GO production.** Base : RC3 Consolidated ; apports ciblés RC4 Stabilization OCR. Ce statut supplante les statuts historiques. Les fichiers historiques ne constituent pas des preuves de cette fusion.

## Résultats vérifiés dans cette livraison

| Vérification | Résultat | Preuve |
|---|---|---|
| Python concepts, OCR, HTTP et OCR → matching | 32/32 tests | `deliverables/validation/fusion/python-tests.log` |
| Java pur (JDK 21), concepts, score, scanner simulé | 34/34 assertions | `java-offline.log` |
| Logique TypeScript Career Copilot | 3 assertions isolées | `career-plan.log` |
| Adaptateur embeddings | 2 tests avec faux encodeur et dossier absent | `embedding-adapter.log` |
| Pipeline supervisé | entraînement/export de trois candidats sur corpus jouet + rejet de fuite d'identifiant | `research-smoke.log` |
| Performance HTTP locale synthétique | 36 requêtes ; médiane 63,99 ms pour 300 offres | `benchmark-http.json` |
| Configurations et dictionnaires | analyse statique | `static-checks.log` |

## Décisions d'intégration
- Service Python unifié authentifié de Consolidated conservé. Ne pas démarrer l'ancien service OCR RC4 sans authentification. Les clients et overlays incompatibles ne sont pas copiés.
- Portée des négations, niveaux, contradictions et mentions multiples de RC4 fusionnés avec la reconnaissance des conjonctions arabes de Consolidated. Index par premier token : évite la compilation/recherche de chaque regex pour chaque phrase. Les déclarations contradictoires sont exclues par prudence ; les règles métier restent séparées.
- `ConceptMatcher.java` et ses cinq assertions RC4 ; Java isolé uniquement. Révocation JWT et tests approfondis Consolidated conservés. Correctifs SMTP historiques conservés, pas certifiés.
- Routes de messagerie différées et métadonnées d'offre de RC4 ; Nginx conserve le cache immutable uniquement sur ressources fingerprintées et les timeouts Consolidated, ajoute noindex sur API.
- Assistant carrière local (offre étudiant), FR/EN/AR : priorités sur compétences requises, complémentaires et points forts. Aucune API générative, aucune transmission supplémentaire de CV, aucun classement ou rejet automatique.
- Adaptateur Sentence Transformers optionnel utilisé par le pipeline de recherche ; aucun poids local disponible, aucune influence sur le matching de production. Rapports d'écarts AP/AUC train-validation ; test fermé jusqu'à sélection. Les tests de l'adaptateur utilisent un faux encodeur, pas un modèle neuronal.

## Conditions de sortie encore ouvertes

| Domaine | État réel |
|---|---|
| 4 échecs Maven historiques | non résolus de manière démontrée ; quatrième non identifié sans Surefire |
| Spring/Angular/Docker/E2E | non compilés ici ; JDK 21, Node 22.16, Maven/Docker absents, dépendances hors cache et DNS Maven bloqué |
| OCR/NLP | testé dans service Python ; parcours navigateur → stockage → ClamAV réel → Spring → MySQL non testé |
| Corpus indépendant | absent ; ne pas utiliser les scores jouets comme preuve scientifique |
| Embeddings | adaptateur de recherche testé avec doublure ; poids et dépendances neuronales absents |
| MFA/passkeys | non implémentés ; ne pas présenter comme fonctionnalité |
| Frontend | améliorations ciblées ; non validé visuellement, pas une refonte intégrale |
| Lighthouse/charge/audit de sécurité | non exécutés ; benchmark local séquentiel uniquement |
| Rapport 60–80 pages | non livré ; dossier de fusion court et rapport historique distincts |
| PowerPoint | nouvelle présentation de synthèse de fusion ; pas de captures fictives |
| Vidéos | anciennes vidéos inchangées, nouveau script de narration à produire, pas de voix ElevenLabs générée |
| SSR/publication/indexation | non finalisés ; pas de domaine, hébergement ni accès Search Console |

## Reproduction
Linux, depuis STAGEFLOW : installer les dépendances `ai-engine/requirements-test.txt`, `ai-evaluation/requirements.txt`, Java et Tesseract avec langues eng/fra/ara et Poppler. Définir `STAGEFLOW_TESSDATA` vers le dossier des traineddata. Exécuter `bash scripts/validation/verify-fusion.sh`.

Pour le backend complet (JDK 25, Maven, Docker), Windows PowerShell : `./scripts/validation/collect-backend.ps1`. Linux : `bash scripts/validation/collect-backend.sh`. Consulter le journal et `surefire-reports` générés. Puis corriger chaque erreur, relancer et obtenir une sortie 0. Pour Angular utiliser une version de Node compatible avec le lockfile (par exemple Node 24.15+ dans la branche 24), `npm ci`, `npm run build`, `npx ng test --watch=false --coverage` dans `frontend`. Exécuter les E2E sur base jetable via CI. Voir `docs/RC3_CONSOLIDATION.md` pour le profil AI privé. Ne jamais utiliser des CV réels sur une instance de test non sécurisée.

## Recherche indépendante
Préparer un corpus autorisé, anonymisé, annoté par des évaluateurs indépendants, avec provenance/licence. Colonnes : `candidate_id,offer_id,profile,offer,label,split`. Les candidats, offres et textes exacts normalisés ne doivent pas traverser les splits. Vérifier manuellement et par similarité les quasi-doublons et les variables sensibles. Fixer les splits avant entraînement ; évaluer les trois modèles et les baselines, sélectionner sur AP validation et consulter une seule fois le test. L'option `--local-encoder` pointe vers un modèle Sentence Transformers déjà téléchargé et vérifié, après installation de `ai-evaluation/requirements-neural.txt`. Ne pas charger d'artefacts non fiables. Les écarts train-validation sont des diagnostics et non une preuve d'absence d'overfitting.
