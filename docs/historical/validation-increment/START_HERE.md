> **RC3 CONSOLIDÉE — NO-GO production.** Consulter [CONSOLIDATION_STATUS.md](CONSOLIDATION_STATUS.md) et [docs/RC3_CONSOLIDATION.md](docs/RC3_CONSOLIDATION.md). Les informations ci-dessous relatives aux versions précédentes sont historiques.

# Démarrer StageFlow RC2 (Windows)

Cette version reste expérimentale ; effectuer une recette locale avant toute démonstration.

1. Décompresser l’archive. Ouvrir PowerShell dans `stageflow`.
2. Installer et lancer Docker Desktop (conteneurs Linux). Vérifier `docker info`.
3. Lancer `powershell -ExecutionPolicy Bypass -File .\start-local.ps1`.
4. Ouvrir http://localhost:8081 et Mailpit http://localhost:8025. Les comptes seedés éventuels sont des comptes démo, voir README historique. Ne jamais les employer en production.
5. Pour le moteur expérimental, mettre `MATCHING_MODE=concepts` dans `.env` puis reconstruire avec `start-local.ps1`. `hybrid` reste le défaut.
6. Pour la recette complète, arrêter la démo avec `stop-local.ps1`, installer JDK 25, Maven et Node 24 compatible avec les engines exacts de `frontend/package-lock.json`, puis exécuter `powershell -ExecutionPolicy Bypass -File .\verify-local.ps1`. Le script utilise un projet Compose temporaire avec volumes dédiés. Ne pas lancer contre une base de production.
7. Lire `FINAL_AUDIT_REPORT.md` et `DELIVERY_CHECKLIST.md` avant toute mise en ligne. La recette locale complète n'a pas été exécutée lors de la préparation de RC2.

Linux/macOS : voir `scripts/validation/verify-full.sh` et README. Pour les commandes Compose directes, créer `.env` à partir de `.env.example` et remplacer les trois secrets avec des valeurs aléatoires cryptographiques. Ne pas committer `.env`.
