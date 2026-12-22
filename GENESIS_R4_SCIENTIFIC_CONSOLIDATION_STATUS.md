# StageFlow Genesis R4 — Unified Scientific Consolidation
**Statut : NO-GO production ; candidat à la compilation locale.**

## Fusion
Base : `STAGEFLOW_5_0_GENESIS_R4_UNIFIED_FUSION_NO_GO.zip`.
Donneur : `STAGEFLOW_CONSOLIDATION_COMPLETE_NO_GO.zip`.
31 fichiers propres au donneur récupérés, dont le corpus synthétique dérivé, le script de quarantaine, son test, le modèle expérimental et ses preuves, ainsi que le PDF et le PowerPoint de consolidation. Les documents et journaux importés sont historiques.
Le backend Java, les migrations, le frontend Angular, Docker et les scripts de lancement sont conservés. Les validations strictes du paramètre RAG `k`, des fuites sur les fenêtres de texte, de la visibilité des jauges Playwright, de la rotation MFA en CI et des snapshots atomiques du runner sont conservées. Le runner vérifie désormais aussi le corpus dérivé ; le contrôle i18n inclut toujours le brouillon espagnol. Aucun ancien fichier source n'a été supprimé.

## Recherche : exécution fraîche
Le corpus de 576 observations reste intact. L'audit historique signale 8 paires inter-partitions au seuil Jaccard 5-grammes de 0,85 ; il échoue volontairement. Le filtrage exclut les deux extrémités, sans lire les labels ni changer les partitions. Le fichier reproduit est identique à `ai-evaluation/synthetic_quarantined.csv` (560 observations, 184 train / 192 val / 184 test). Le corpus dérivé passe l'audit heuristique avec 0 paire. La reproduction et les empreintes figurent dans `deliverables/validation/r4-final-merge/quarantine-reproduced.json`.

Le nouvel entraînement de Dummy, Logistic Regression et Random Forest, et les baselines lexicales, a été exécuté sur ce corpus. Résultats :

| Méthode | AP validation | AP train (modèles supervisés) |
|---|---:|---:|
| char_tfidf | 0.897825 | — |
| logistic | 0.563739 | 1.000000 |
| random_forest | 0.357446 | 1.000000 |
| dummy | 0.333333 | 0.347826 |
| word_tfidf | 0.336360 | — |
| concept_overlap | 0.416667 | — |

Char TF-IDF est la meilleure méthode sur la validation ; le modèle supervisé retenu pour l'export de recherche est Logistic Regression. Les résultats train/validation signalent un surapprentissage important. Le test dérivé a déjà été examiné dans les versions précédentes et ne constitue pas un holdout indépendant. Aucun modèle n'est activé en production ; aucune conclusion de généralisation ou de probabilité d'embauche n'est autorisée. L'absence de quasi-doublons selon cette heuristique n'établit pas une absence totale de fuite.

## Preuves et limites
223 tests et assertions isolés réussis : 52 Python IA, 42 recherche, 20 outils opérateur, 19 Nginx, 34 Java matching, 15 TOTP, 9 transport, 10 Career Copilot, 10 Time Machine, 12 Skill Universe. Le contrôle TypeScript des dictionnaires réussit également. Runner terminé : 12 PASS, 1 FAIL (corpus historique), 19 BLOCKED.

Voir les journaux de `deliverables/validation/r4-final-merge/fresh/`, le nouvel `research/evaluation.json` et `training.log`. Les journaux antérieurs sont conservés pour traçabilité ; ils ne sont pas des preuves fraîches. La suite isolée ne remplace pas les tests Maven, Angular, Playwright, MySQL, ClamAV et Docker réels. Java 21 et Node 22 sont présents ici, mais Maven et Docker sont absents ; la validation complète reste bloquée. Corpus indépendant, vrais embeddings, Passkeys, LLM réel et déploiement public non validés. Vidéos ElevenLabs conservées ; PDF/PPT de consolidation importés, pas de nouvelle production audiovisuelle.

## Démarrer sur Windows
Lire `CODEX_LOCAL.md`. Extraire ce ZIP dans un nouveau dossier, démarrer Docker Desktop, ouvrir le dossier STAGEFLOW dans VS Code/Codex. Lancer `docker info`, puis `.\START_WINDOWS.bat` ; consulter http://localhost:8081 seulement après un démarrage réussi. Pour valider intégralement, utiliser les procédures locales et une stack de test isolée. Ne jamais publier cette version sans recette complète.

## Reproduire la recherche
Depuis la racine STAGEFLOW :
```sh
python ai-evaluation/quarantine_synthetic_duplicates.py --source ai-evaluation/platinum_synthetic_corpus.csv --output /nouveau/corpus.csv --report /nouveau/quarantine.json --confirm-synthetic-only
python ai-evaluation/independent_validation.py --dataset ai-evaluation/synthetic_quarantined.csv --output /nouveau/research --provenance "Synthetic derived corpus; previously examined partitions; diagnostic only" --synthetic-diagnostic
python scripts/validation/genesis-gates.py --full --online --output /nouveau/gates
```
Utiliser des chemins d'output nouveaux et adaptés au système. Le runner renvoie un code non nul tant que les gates obligatoires échouent ou restent bloquées.
