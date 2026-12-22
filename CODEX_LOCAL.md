# Démarrer la validation locale avec Codex (Windows)

Extraire ce ZIP dans un dossier neuf, ouvrir le dossier STAGEFLOW (avec backend et frontend) dans VS Code/Codex. Démarrer Docker Desktop. Ne pas utiliser de base de production ni de données personnelles.

## Étape 1 — diagnostic
Dans PowerShell à la racine du projet :
```powershell
java -version
mvn -version
node -v
npm -v
docker info --format '{{.ServerVersion}}'
docker compose version
```
Vérifier les contraintes du pom.xml et de package.json/lockfile ; installer les versions compatibles avec autorisation. Ne pas rétrograder silencieusement le projet.

## Étape 2 — rapport Maven
```powershell
powershell -NoProfile -File .\scripts\validation\collect-backend.ps1
```
Lire le journal et les XML de la nouvelle exécution dans deliverables/validation/local-*. Corriger les erreurs de cause racine, pas seulement les assertions. Confirmer les quatre régressions historiques.

## Étape 3 — validation complète locale
Arrêter les autres stacks StageFlow locales pour libérer les ports. Le script suivant crée une stack de test éphémère et supprime uniquement ses propres volumes ; ne pas le modifier pour viser une base existante.
```powershell
powershell -NoProfile -File .\verify-local.ps1
```
Puis, pour lancer la démo locale :
```powershell
.\START_WINDOWS.bat
```
Adresse prévue : http://localhost:8081. Mail de test : http://localhost:8025.

## Prompt Codex
Travaille directement sur ce dossier fusionné. Lis GENESIS_R4_SCIENTIFIC_CONSOLIDATION_STATUS.md et les rapports frais. Initialise une sauvegarde Git sans secrets si nécessaire. Résous d'abord les dépendances et les erreurs Maven et Angular. Exécute les tests complets sur une stack locale isolée et vérifie les nouveaux scénarios Playwright. Conserve les deux corpus (historique et dérivé), sans promouvoir le modèle expérimental. Conserve la MFA obligatoire, les seuils Lighthouse et les contrôles anti-leakage. Ne désactive aucun test. N'active pas l'overlay IA de production et ne publie rien sans autorisation. Fournis les logs, codes de sortie et blocages précis. Ne déclare la version finale que sur preuves vérifiables.
