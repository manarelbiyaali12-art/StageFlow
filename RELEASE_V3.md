# StageFlow 3.0 — AI Recruitment Intelligence | RC2

**État : release candidate non compilée intégralement. Ne pas publier en production.**

RC2 est construite exclusivement à partir de RC1. Voir [audit RC2](FINAL_AUDIT_REPORT.md), [checklist](DELIVERY_CHECKLIST.md) et les nouvelles preuves dans `deliverables/validation/rc2/`. Les vidéos, captures, rapports PDF/DOCX, présentations et logs hors du sous-dossier `rc2` sont historiques ; ils ne représentent pas une recette de RC2. Les instructions et résultats historiques ci-dessous ne doivent pas être attribués à RC2.

---

# StageFlow 3.0 — AI Recruitment Intelligence Platform | RC1

Cette release candidate est une évolution du ZIP original, sans remplacement des huit migrations SQL, ni refonte du design. Le mode expérimental Smart Match 3.0 est opt-in et non neuronal. Les fonctionnalités d'origine restent dans l'archive ; aucun fonctionnement de bout en bout n'est certifié.

## Démarrage Windows
1. Décompresser dans un dossier sans caractères spéciaux. Installer et démarrer Docker Desktop.
2. Dans PowerShell : `powershell -ExecutionPolicy Bypass -File .\start-local.ps1`.
3. Pour activer V3, modifier `.env` : `MATCHING_MODE=concepts`, puis `docker compose up -d --build`. Ouvrir `http://localhost:8081`. Pour revenir au moteur précédent, remettre `hybrid` et relancer Compose.
4. Lancer `powershell -ExecutionPolicy Bypass -File .\verify-local.ps1` sur un poste de développement disposant de JDK 25, Maven, Node 24 et Docker. Ce script teste la version par défaut ; répéter les parcours avec V3 activée.

## Nouveautés
- Dictionnaire technique multilingue de 38 concepts et score absolu binaire (pas de percentile), explication et fallback sûr.
- Nouveau critère de score et libellés EN/FR/AR dans le panneau Angular existant.
- Mode sélectionnable `rules`, `hybrid`, `concepts`. Le mode hybrid est le défaut, car la couverture métier de V3 est limitée.
- Contrôle ClamAV opt-in en développement et obligatoire en production ; réseau privé et rejet si scanner indisponible.
- 19 assertions Java indépendantes et benchmark reproductible sur 30 cas synthétiques. 110 fichiers TypeScript analysés syntaxiquement, 343 clés de traduction en parité, 8 migrations identiques.
- Évaluation optionnelle d'un checkpoint neuronal local ; non exécutée faute de poids et de dépendances. Pas de claims ML entraîné ou validé.

## Démos et présentation
Les vidéos et captures originales sont conservées comme médias historiques. Nouveau PowerPoint de 25 diapositives (PPTX et PDF) dans `deliverables/presentations`, et dossier technique de 10 pages (DOCX et PDF) dans `deliverables/reports`. La voix naturelle nécessite un service TTS et un vrai enregistrement navigateur. Aucun déploiement effectué.

## Priorités non clôturées
Compilation Maven/Angular, E2E, ClamAV réel, MFA, OCR, modèle neuronal et Career Copilot génératif, données indépendantes, fairness, charge, accessibilité complète, narration et déploiement. Voir `docs/SMART_MATCH_V3.md` et `docs/V3_SECURITY_AND_RELEASE.md`. Java 21 et Node 22 disponibles ici, Maven/Docker indisponibles. Ne pas vendre ni publier en production sans recette complète.
