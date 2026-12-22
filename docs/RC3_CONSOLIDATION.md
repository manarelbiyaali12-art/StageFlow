# RC3 — Consolidation technique et procédure de validation

**Statut : NO-GO production.** Base unique : `STAGEFLOW_3_0_RC3_WIP_CHECKPOINT.zip`. Il ne s'agit pas de la Professional Final Release.

## Démarrer et diagnostiquer sur Windows

Prérequis du projet conservé : JDK 25, Maven, Node 24 compatible avec les versions verrouillées, Docker Desktop actif, accès aux registres de dépendances. Utiliser un environnement de développement sans données personnelles réelles.

1. Extraire le ZIP dans un nouveau dossier. Ne pas remplacer une base MySQL existante sans sauvegarde.
2. Depuis PowerShell à la racine, lancer `powershell -ExecutionPolicy Bypass -File .\scripts\validation\collect-backend.ps1`. Le script conserve `maven-verify.log`, le répertoire `surefire-reports`, JaCoCo si disponible et le code de sortie. Les rapports de l'ancien échec ne sont pas inclus dans le ZIP initial : le quatrième échec ne peut pas être identifié ici.
3. En cas d'échec, examiner les causes réelles, conserver les contrôles de sécurité et ne pas modifier les assertions pour cacher une régression. Le test de membre supprimé distingue maintenant 401 (ancien JWT révoqué) et 403 (nouvelle session authentifiée mais sans appartenance à l'entreprise). Ce changement est une hypothèse de correction fondée sur le code, à confirmer par Maven.
4. Une fois le backend vert, lancer `verify-local.ps1` pour vérifier Angular, Playwright et Docker. Les tests de sécurité ajoutés sont exécutés par Maven. Les tests historiques de RC3 ne valent pas preuve pour le nouveau code.

## Activer l'intégration IA en développement/staging isolé

Le mode historique `hybrid` reste le défaut de la configuration normale. Le service expérimental est optionnel ; ne pas l'activer en production avant validation intégrale. Le worker n'est pas publié sur l'hôte.

```powershell
Copy-Item .env.example .env # seulement si .env n'existe pas
# Configurer JWT_SECRET dans .env, puis ajouter un AI_ENGINE_TOKEN distinct.
# Générer un secret cryptographique de 48 octets :
$b = New-Object byte[] 48
$r = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$r.GetBytes($b); $r.Dispose()
[Convert]::ToBase64String($b)
# Ajouter AI_ENGINE_TOKEN=<valeur obtenue> dans .env. Ne jamais le committer.
# Ajouter AI_OCR_ENABLED=true pour tester les CV scannés.
docker compose -f docker-compose.yml -f docker-compose.ai.yml config --quiet
docker compose -f docker-compose.yml -f docker-compose.ai.yml up -d --build --wait --wait-timeout 300
```

Ouvrir `http://localhost:8081`. Attendre le chargement des signatures ClamAV avant les uploads ; si le scanner est indisponible, l'upload est refusé. Ne pas désactiver le scan pour contourner cet échec. Le matching Python est utilisé par les routes étudiantes existantes (batch d'offres, règles 80 % et concepts 20 %, abstention ou repli sur règles). Le recruteur garde son score déterministe. L'OCR est limité aux nouveaux CV dont l'extraction Java retourne EMPTY. Les anciens PDF, PDF partiellement scannés, traitements asynchrones et exposition d'un statut OCR distinct restent à traiter. L'intégration Java/Angular/Docker n'a pas été exécutée ici. Le service Python HTTP a été testé séparément, y compris OCR réel sur un PDF de test. Le temps d'OCR peut occuper une transaction ; tester les délais et la concurrence avant staging à plusieurs utilisateurs.

## Validation scientifique

`ai-evaluation/independent_validation.py` accepte un CSV licite et anonymisé avec colonnes `candidate_id,offer_id,profile,offer,label,split`. Les partitions `train,val,test` doivent être fixées à l'avance, disjointes pour candidats et offres. Le script contrôle doublons exacts, chevauchements de textes et identifiants, entraîne les vectoriseurs sur train, compare les baselines et modèles sur validation, puis mesure le modèle sélectionné sur test. Un encodeur multilingue local pré-entraîné est optionnel avec `--local-encoder` et le paquet `sentence-transformers` installé séparément. Aucun poids d'encodeur n'est livré, téléchargé ou validé. Ne pas interpréter le score comme une probabilité d'embauche.

```bash
python ai-evaluation/independent_validation.py --dataset /chemin/vers/corpus.csv --provenance 'Source, licence, protocole de labellisation' --output research-run-01
```

Utiliser les données réelles uniquement dans un cadre autorisé. Les 72 lignes générées temporairement pour tester le fonctionnement du script n'ont pas été conservées et aucun score scientifique ni modèle de jouet n'est livré. Un audit de quasi-doublons, de biais et des labels indépendants demeure nécessaire. L'artefact de recherche n'est pas branché au produit ; le service intégré reste déterministe.

## SEO, performance et sécurité

- `scripts/validation/load-public.js` : scénario k6 à lancer uniquement sur un staging autorisé, via `k6 run -e STAGEFLOW_BASE_URL=https://votre-staging ...`. Non exécuté ici.
- `scripts/validation/check-public.sh` : contrôles HTTP HTTPS, robots, sitemap et noindex des espaces privés. Non exécuté en l'absence de domaine et d'instance publique.
- Ne pas activer `SEO_INDEXING_ENABLED` avant validation des offres authentiques, du rendu public, de la sécurité et de la confidentialité. Search Console, sitemap et test de résultats enrichis à réaliser sur le domaine réel.
- La MFA, les embeddings en production, SSR, JobPosting, un audit externe de sécurité, les tests de charge réels et la recette navigateur restent nécessaires. Pas de promesse de sécurité absolue, de performance Google ni de conformité réglementaire.
- Les médias et rapports RC1 conservés sous `deliverables/` sont historiques. Ils ne décrivent pas cette consolidation. Produire les nouveaux médias et rapports uniquement après la recette complète, comme demandé.
