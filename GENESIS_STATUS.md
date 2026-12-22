# StageFlow 5.0 Genesis — validation partielle / NO-GO production

Base : STAGEFLOW_PROJET_COMPLET_ELEVENLABS.zip. L'archive complémentaire Unified Final Candidate n'a pas été retrouvée ; aucune fusion de cette archive n'est revendiquée. Le code Angular / Spring Boot / MySQL et les migrations V1 à V9 sont conservés. Les narrations et la vidéo ElevenLabs d'origine sont conservées à l'identique.

## Changements de cette livraison
- Pipeline de recherche : normalisation Unicode NFKC, contrôle des identifiants et documents entre splits, contrôle des préfixes effectivement utilisés (65 000 / 10 000 caractères), vectorisation ajustée sur les préfixes train uniquement. Sept tests de non-régression supplémentaires.
- Sélection de recherche : comparaison des baselines et des modèles supervisés sur AP validation avant accès test. Le meilleur moteur de pertinence est distinct du meilleur modèle entraînable ; aucune promotion en production.
- Career Time Machine (première intégration Angular non compilée) : simulation locale sur les offres publiques chargées (première page, 50 demandées), avec compétences réelles déclarées et hypothétiques ; couverture avant/après des compétences requises, offres nouvellement couvertes, compétences manquantes. Aucune modification du profil, aucun score d'embauche. Traductions FR/EN/AR. Dix assertions TypeScript isolées.
- Scripts de démarrage/arrêt Linux et Windows ; vérification syntaxique bash seulement. Le lancement Docker reste à vérifier.
- Script central de collecte PASS/FAIL/BLOCKED et rapports frais. Voir deliverables/validation/genesis/gates-summary.json. Les premières tentatives de collecte ont été interrompues à cause de la limite d'exécution ; les journaux sont conservés.

## Preuves fraîches
38 tests moteur Python (OCR configuré) et 22 tests recherche Python, tous réussis. Java matching, TOTP, transport Java/Python, Career Plan, Career Time Machine et dictionnaires TypeScript : contrôles isolés réussis. Aucun de ces contrôles ne remplace Maven, Angular ou Playwright.

Le benchmark réexécuté porte exclusivement sur les 576 couples synthétiques historiques (192 par split). Char TF-IDF : AP validation 0,89238, test 0,96852 ; Logistic Regression : AP validation 0,56438. Le modèle supervisé n'est pas promu. Aucun corpus indépendant, aucun vrai poids neuronal chargé. Les contrôles de quasi-doublons, de provenance et de temporalité restent nécessaires.

## Limites bloquantes
Maven et Docker absents, Java 21 / Node 22 au lieu des versions déclarées. npm ci --offline interrompu sans installation réussie. Les quatre régressions historiques Java restent non reproduites et non corrigées de façon démontrée. Pas de compilation Angular complète, recette visuelle, SSR, audit de sécurité live, passkeys, récupération autonome MFA, charge full stack, Lighthouse, ClamAV réel ou déploiement. Pas de nouveau rapport académique intégral, PowerPoint final ni vidéo Genesis : les livrables précédents sont historiques. Digital Twin/Skill Universe complets, LLM RAG, espagnol et autres fonctionnalités du cahier des charges restent non livrés. Aucun module Academy ajouté.

## Reproduction
`python scripts/validation/genesis-gates.py --full --output /chemin/vers/nouveau-dossier` (ajouter `--online` pour autoriser npm à télécharger les dépendances). Les validations isolées sont exécutées séparément. Les gates d'intégration restantes exigent une recette réelle dans un environnement autorisé ; ce script ne peut pas les promouvoir automatiquement.

Sur Windows avec Docker Desktop, utiliser START_WINDOWS.bat. Sur Linux avec Docker Compose et Python, `bash START_LINUX.sh`. Ne pas utiliser en production ni avec de vrais CV avant validation complète. Voir README.md et docs/PLATINUM_RC2_ACCEPTANCE.md pour les procédures existantes.
