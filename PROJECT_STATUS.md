> **R4 Unified Scientific Consolidation — NO-GO production.** Lire [GENESIS_R4_SCIENTIFIC_CONSOLIDATION_STATUS.md](GENESIS_R4_SCIENTIFIC_CONSOLIDATION_STATUS.md) et les preuves fraîches sous `deliverables/validation/r4-final-merge/`. Les sections suivantes sont historiques.

> **Genesis R4 — fusion des deux branches (NO-GO production).** Les résultats courants sont dans [GENESIS_R4_MERGED_STATUS.md](GENESIS_R4_MERGED_STATUS.md). Les sections ci-dessous et les médias sont historiques.

# StageFlow 5.0 Genesis R3 — NO-GO production

Base: Genesis R2; architecture conservée. Aucun changement de migration Flyway historique. Aucun nouveau modèle ou corpus indépendant livré. Aucune nouvelle narration : les ressources ElevenLabs historiques sont conservées.

## Changements réellement effectués
- Validation ML : contrôle quasi-doublons obligatoire avant entraînement par défaut, avec dérogation explicite réservée au diagnostic synthétique. Les huit quasi-doublons signalés sur le corpus historique restent présents. Aucune modification des partitions ni promotion du modèle. Les tests de non-régression vérifient le refus de ce corpus avant création d'artefacts.
- Encodeurs : vérification d'un manifeste SHA-256 approuvé indépendamment, avant chargement des poids locaux; refus des fichiers imprévus, des liens symboliques, des formats exécutables usuels et des checkpoints sans safetensors. Tests sur fichiers fictifs, pas sur poids réels. Le benchmark sémantique applique également le gate anti-leakage. Un contrôle de hash ne prouve ni licence ni sécurité absolue ; utiliser un répertoire immuable et un manifeste de confiance.
- Copilot RAG expérimental : récupération lexicale bornée, sources identifiées, validation du JSON et des références, refus sans contexte, fournisseur HTTP Ollama loopback (sans proxy ni redirection). CLI `scripts/validation/local-career-rag.py`. Pas de branchement au backend Angular/Spring ni de génération LLM réelle exécutée. Utiliser uniquement contexte non personnel autorisé et serveur Ollama réellement hors ligne, modèle local vérifié. La validation d'identifiants ne garantit pas la fidélité de la réponse. Aucun outil d'action ni décision de recrutement.
- Digital Twin : affiche désormais formation, domaine, disponibilité, villes préférées, langues, intitulé professionnel et nombre de CV depuis le profil déjà chargé. Informations déclaratives seulement. Interface CSS responsive et clés FR/EN/AR ; Angular non compilé ici. Pas de certifications vérifiées ni de 3D.
- E-mails : nouvelle horloge de claim par message, évite de démarrer une lease déjà presque expirée dans un batch lent ; ne stocke plus le texte d'une exception SMTP, qui pourrait révéler données privées ou secrets. Test adapté à ce contrat de confidentialité. Correction non compilée avec Spring/Maven ici. L'outbox reste at-least-once et un SMTP très lent peut toujours dépasser la lease.
- Espagnol : 23 clés Genesis traduites dans `es-genesis.draft.ts`, contrôle de type réussi, non activées comme langue complète.
- Gate ciblé Maven ajouté pour PrivacyLifecycleIntegrationTest, TeamIntegrationTest, EmailDispatcherTest. Les quatre correctifs historiques étaient déjà présents dans R2 (transaction d'écriture pour export/audit, 401 pour session révoquée et 403 pour session authentifiée sans droit, mock claim pour envoi et retry). Aucun résultat Maven frais.

## Exécutions R3
Les journaux sont sous `deliverables/validation/genesis-r3/`.
- Python moteur/OCR : 50 tests, OK. Dont cinq tests de manifeste et sept tests RAG avec doublure de fournisseur.
- Recherche ML : 28 tests, OK.
- Java matcher et TOTP : contrôles isolés PASS, pas Spring. Le transport Java/Python a affiché deux étapes réussies mais la commande globale a été interrompue : statut INCOMPLET.
- TypeScript dictionnaires FR/EN/AR + brouillon ES : code 0. Skill Universe : 12 assertions, code 0.
- Audit quasi-doublons : code 1, huit paires suspectes. npm ci --offline : code 1, ENOTCACHED et Node insuffisant. Pas de compilation Angular ni de test navigateur.

## Blocages et limites
Archive Unified Final Candidate absente ; fusion non effectuée. Maven et Docker absents, Java 21 et Node 22.16.0 au lieu des versions déclarées, résolution DNS du dépôt Maven impossible. Aucun nouveau corpus indépendant licite, poids neuronal ou modèle Ollama réel. MFA autonome/Passkeys non réalisées. Refonte 3D, espagnol intégral, SSR, Lighthouse, audit live, charge Full Stack, HTTPS public non réalisés. Le rapport et PowerPoint R2 et la vidéo historique ne représentent pas une démonstration R3. Aucun GO production.

## Reproduction sur environnement autorisé
Depuis la racine, `python scripts/validation/genesis-gates.py --full --online --output /nouveau/dossier` (JDK, Maven, Node et Docker compatibles). `mvn -B -Dtest=PrivacyLifecycleIntegrationTest,TeamIntegrationTest,EmailDispatcherTest test` depuis backend, puis `mvn -B clean verify`. Pour le corpus indépendant, suivre docs/INDEPENDENT_CORPUS_PLAN.md ; ne pas réutiliser le holdout signalé pour le réglage. Ne pas utiliser de CV personnels avant validation complète. Pour le RAG, créer un JSON liste d'objets id/text non personnels autorisés et exécuter `python scripts/validation/local-career-rag.py --context contexte.json --model MODELE_LOCAL --question "Java Spring" --confirm-local-authorized-context` avec Ollama réellement local et hors ligne. Cette CLI ne démarre pas le serveur et ne télécharge pas de modèle.
