# StageFlow — candidat consolidé, NO-GO production

## Fusion R4 et validations nouvelles
Base R4 Fusion ; dix fichiers issus de R4 Consolidated (voir merge.json) : plan 12 semaines, jauges, contrôle des sources RAG, overlay Docker IA optionnel, trois scénarios Playwright. Les exigences MFA et Lighthouse plus strictes de Fusion sont conservées. Les scénarios Playwright sont fournis, non exécutés. Aucun changement des migrations ni de l'algorithme en production.

## Recherche
Le corpus historique (576 lignes) est conservé, avec son échec d'audit. Le script quarantine_synthetic_duplicates.py retire les deux extrémités des huit paires signalées, soit 16 lignes, sans utiliser les labels, ni déplacer les partitions. Corpus dérivé : 184 train, 192 validation, 184 test. Audit Jaccard 5-grammes au seuil .85 : 0 paire. Ce corpus synthétique dérivé d'un test déjà examiné n'est pas une validation indépendante. Les doublons sémantiques peuvent échapper à cet audit.
Réentraînement effectif : régression logistique, Random Forest, Dummy, comparaison TF-IDF. AP validation : .5637 logistique, .3574 forêt, .3333 dummy, .8978 TF-IDF caractères. AP test logistique .7417, ROC-AUC .9033 ; AP test TF-IDF caractères .9700, à interpréter comme diagnostic uniquement. AP train 1.0 pour logistique et forêt : risque de surapprentissage manifeste. Aucun modèle promu. Les scores ne sont pas des probabilités d'embauche.

## Preuves fraîches
Voir deliverables/validation/final-increment/fresh_summary.json et les logs. 51 tests IA/OCR, 42 recherche, 20 outils opérateur, 19 scénarios Nginx fixture, 34 assertions Java matching/scanner simulé, 15 TOTP, 9 transport Java/Python, 10 career planning, 10 Time Machine, 12 Skill Universe. Type-check i18n FR/EN/AR isolé. Le premier runner a été interrompu ; audit dérivé, i18n et installation npm ont été repris séparément. Pas de compilation Angular ni de recette Spring.

## Ce qui reste bloqué
Pas de Maven ni Docker, Java 21 au lieu de 25, Node 22.16.0 insuffisant pour les dépendances, npm offline ENOTCACHED. DNS externe indisponible. Pas de checkpoint neuronal approuvé, de sentence-transformers installé, d'Ollama, ni de corpus indépendant autorisé. RAG local expérimental uniquement, pas de connexion à un LLM réel. Digital Twin descriptif et Skill Universe existants, pas de refonte 3D ni validation navigateur. MFA TOTP/récupération opérateur testés sur fixtures ; Passkeys et récupération autonome non livrées. MySQL, ClamAV réel, Playwright, Lighthouse et charge full stack non validés. Pas de déploiement public. Vidéo ElevenLabs historique conservée, pas de nouveau montage.

## Reproduire
Sur un poste compatible et connecté, lire START_HERE.md et les instructions historiques de lancement. Exécuter `python scripts/validation/genesis-gates.py --full --online --output /nouveau/dossier` ; l'audit historique doit échouer, l'audit dérivé doit passer. Pour la recette réelle, démarrer le stack isolé, exécuter Maven, Playwright et release-quality.sh selon les guides. Le modèle de recherche n'est pas activé. Pour un checkpoint approuvé, utiliser ai-evaluation/verify_real_encoder.py ; pour le LLM local, scripts/validation/local-career-rag.py avec contexte non personnel autorisé. Ne pas publier tant que les critères d'acceptation ne passent pas.

## Livrables
Nouveau dossier technique de consolidation PDF et nouveau PowerPoint. Rapport académique historique de 75 pages conservé séparément ; le nouveau dossier est un addendum et non une réécriture intégrale. Vidéo et deux audios ElevenLabs dans deliverables/videos/ElevenLabs/.
