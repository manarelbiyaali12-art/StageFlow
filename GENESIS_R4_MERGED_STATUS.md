# Genesis R4 — fusion des branches Fusion et Consolidated

**NO-GO production.** Base R4 Fusion, avec intégration ciblée de R4 Consolidated. Aucune compilation complète ni déploiement revendiqués.

## Changements réellement intégrés
- Career Insights : horizon 2/4/8/12 semaines, indicateurs natifs de demande et libellés accessibles, micro-interactions respectant reduced motion. Logique pure TypeScript testée ; rendu Angular non vérifié.
- RAG expérimental local : validation des listes et dictionnaires de sources, contrôle strict du paramètre k, tests des entrées malformées. Le LLM réel et son intégration API ne sont pas validés.
- Trois fichiers Playwright importés (six cas supplémentaires), dont un contrôle non-vacu de présence d'indicateurs ; non exécutés.
- Overlay `docker-compose.prod-ai.yml` importé comme option expérimentale uniquement, jamais activé ; ne pas utiliser en production avant recette complète. Le mode hybrid par défaut et la configuration MFA obligatoire restent inchangés.
- Progression atomique du runner, conservation de tous les gates Fusion et typage supplémentaire du brouillon espagnol. CI recherche conserve les tests existants et ajoute le test de rotation MFA.
- Tests anti-leakage : assertions explicites sur les fenêtres profile_window/offer_window. Implémentation de recherche et diagnostics AP/ROC-AUC de Fusion conservés.
- En-têtes Nginx privés, seuils Lighthouse 90/95/95, migrations et code Java préservés. Aucun modèle promu. Aucun changement aux vidéos et narrations historiques ElevenLabs.

## Exécution fraîche
Référence : `deliverables/validation/genesis-r4-merged/fresh/gates.json`.
11 groupes PASS, 1 FAIL, 19 BLOCKED. 222 tests et assertions isolés réussis : Python IA/OCR 52, recherche 41, outils opérateur 20, Nginx fixture 19, Java matcher 34, TOTP 15, transport Java/Python 9, Career Plan 10, Time Machine 10, Skill Universe 12. Type-check isolé des dictionnaires FR/EN/AR et brouillon ES réussi. Ces vérifications ne sont pas équivalentes à 222 tests de bout en bout.

L'audit de quasi-doublons retourne FAIL : 8 paires train/test au seuil Jaccard 0,85. Ne pas supprimer ni assouplir le contrôle pour obtenir un PASS ; revoir la provenance et constituer un corpus indépendant autorisé, puis verrouiller ses partitions avant évaluation. Le corpus historique est synthétique.

## Blocages
Maven et Docker absents ; JDK local 21, Node 22.16.0 ; cache npm incomplet (tentative npm ci --offline échouée). Aucun test Maven frais, aucune compilation Angular, aucun test Docker/MySQL/ClamAV réel ou Playwright. LLM réel, poids neuronaux, corpus indépendant, Passkeys, récupération autonome, traduction ES complète, SSR, Lighthouse, audit live, déploiement et vidéos actualisées restent non validés ou non implémentés. Aucune nouvelle vidéo ni rapport académique intégral : les livrables historiques sont conservés.

## Suite sur Windows
Voir `CODEX_LOCAL.md`. Les rapports R4 antérieurs sous `deliverables/validation/genesis-r4/` sont historiques, non des résultats de cette fusion. Les seuils et protections n'ont pas été réduits.
