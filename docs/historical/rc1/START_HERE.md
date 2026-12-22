# StageFlow 3.0 RC1 — commencer ici

Lire [RELEASE_V3.md](RELEASE_V3.md) pour activer Smart Match V3 et connaître les résultats réels. Les instructions historiques ci-dessous restent utiles.

# StageFlow — Professional Launch Candidate
**Your talent. Your future. Your flow.**

Un seul projet, fondé sur le checkpoint 2. Le ZIP contient les sources Angular/Spring Boot/MySQL, la documentation, la branche améliorée, les tests ajoutés, les médias et les preuves hors ligne. Ce n'est pas un service Internet déjà déployé et la compilation intégrée reste à effectuer.

**Sur Windows** : installer/démarrer Docker Desktop puis ouvrir PowerShell dans ce dossier. `powershell -ExecutionPolicy Bypass -File .\start-local.ps1`. Le script génère un `.env` local sûr si absent, ne supprime aucune donnée et lance Docker. Accéder à http://localhost:8081. Pour les tests complets, utiliser `verify-local.ps1` (Java 25/Maven/Node 24/Docker, internet). Ne pas partager le `.env`.

**Avant ouverture publique** : lire `FINAL_AUDIT_REPORT.md` et `docs/PUBLIC_LAUNCH.md`. Le mode production doit utiliser une base vierge, sans comptes démo. Le référencement n'est activé qu'après validation. Les captures et vidéos utilisent l'ancienne démonstration, pas la nouvelle branche exécutée.
