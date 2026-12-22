# StageFlow — Pack complet avec narration ElevenLabs

## Commencer ici
- Code source : frontend/, backend/, service IA, configuration Docker et scripts de validation conservés intégralement de la base Platinum RC2.
- Installation : README.md et start-local.ps1 (Windows). Lire les prérequis et les commandes avant de les exécuter.
- Validation : PROJECT_STATUS.md, PLATINUM_RC2_STATUS.md et docs/PLATINUM_RC2_ACCEPTANCE.md.
- Rapport principal : deliverables/reports/StageFlow_4.0_Platinum_RC2_Rapport_academique.pdf (75 pages).
- Soutenance : deliverables/presentations/StageFlow_4.0_Platinum_RC2_Soutenance.pptx (14 diapositives) et PDF associé.
- **Vidéo recommandée : deliverables/videos/ElevenLabs/StageFlow_Demonstration_FR_ElevenLabs.mp4** (8 min 49,56 s, 1920 x 1080, voix Antoine).
- Kit CapCut : même dossier ElevenLabs, avec deux MP3 originaux, narration assemblée M4A, 30 visuels JPG et timeline.

Les anciennes vidéos restent disponibles pour l'historique ; ne pas les choisir à la place de la nouvelle narration. Le nouveau montage utilise des captures archivées et des schémas, non une capture interactive du site en direct. Sa synchronisation reste indicative.

## Périmètre de cette livraison
Le code de la RC2 est conservé sans changement ; le kit audiovisuel est intégré sans ZIP imbriqué ni copie redondante de la vidéo. Les branches Unified Final Candidate et Release Closure Candidate ont été comparées par inventaire et lecture de leurs statuts. Elles contiennent des différences de code et des outils propres (notamment audit Surefire et récupération TOTP assistée dans Closure), qui ne sont pas fusionnés ici pour éviter une régression non testée. Conserver ces archives séparément comme sauvegarde.

## Statut technique
NO-GO pour la production publique. Les journaux de la RC2 rapportent 136 contrôles isolés et 800 requêtes locales du service IA, pas une validation intégrée. Le corpus ML est synthétique. Maven/MySQL, Angular/Playwright, Docker full stack, audit de sécurité, Passkeys, vrais poids neuronaux et déploiement restent à valider. Aucun test fonctionnel n'a été relancé pour cette opération d'assemblage. La vérification porte sur l'intégrité du ZIP et la conservation des fichiers originaux. Aucun accès ni clé personnelle n'est requis pour lire le dossier.
