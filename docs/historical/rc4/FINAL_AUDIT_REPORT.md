> **RC4 update:** See [RC4_STATUS.md](RC4_STATUS.md) for current validated changes and [RC4 OCR and validation](docs/RC4_OCR_AND_VALIDATION.md) for startup and release gates. The following content describes earlier releases and is historical where it conflicts.

# Audit de livraison — StageFlow 3.0 RC2

## Base et périmètre
Unique base : `STAGEFLOW_3.0_AI_RECRUITMENT_INTELLIGENCE_RC1.zip`. Les sources, fonctionnalités, stack et migrations V1–V8 sont conservées. Les anciens livrables sont historiques et ne prouvent pas le fonctionnement de RC2. Le diff et les empreintes sont dans `deliverables/validation/rc2/`.

## Corrections implémentées
| Zone | Modification | Validation actuelle |
|---|---|---|
| Smart Match | Dictionnaire 68 concepts, heuristique de négation et d’apprentissage, profil séparé des compétences déclarées | Java isolé et benchmark synthétique exécutés |
| Matching dynamique | Invalidation locale après commit de mise à jour, transition, modération, expiration ; synchronisation de construction du snapshot | Code écrit, intégration Spring non exécutée |
| Offre | Mise à jour du booléen required sur la ligne existante au lieu de supprimer/recréer | Code écrit, MySQL non testé |
| CV | Scan des octets avant validation PDFBox et stockage, rejet PDF invalide/chiffré/vide ; suppression après commit, compensation sur rollback | JUnit écrit, non lancé |
| Sécurité | ProductionGuard refuse Swagger public et scan désactivé même si configuration surchargée | JUnit écrit, non lancé |
| UX | Champ ville lié aux filtres URL, traductions landing, focus, RTL logique et mobile | Dictionnaires type-checkés, syntaxe TS analysée ; aucun navigateur |
| Exploitation | Windows stop/reset, timeout du démarrage, validation Compose, Maven clean verify | Scripts écrits, PowerShell et Docker non disponibles |

## Résultats effectivement obtenus
- RC1 : 19 assertions isolées rejouées. RC2 : 29 assertions isolées réussies (matching et protocole scanner simulé). Pas de serveur ClamAV réel.
- Benchmark Java/Python sur les mêmes 30 paires synthétiques : 26 scores et 4 abstentions. C27/C28, précédemment faux positifs, deviennent des abstentions. AP et AUC 1.0 sur les seuls 26 cas couverts ; couverture 86,67 %. Ces exemples ont guidé les corrections : pas de preuve indépendante. Aucune revendication d’amélioration du matching complet sur des recrutements réels.
- TypeScript 5.8.3 : typecheck limité aux dictionnaires EN/FR/AR réussi ; analyse syntaxique des sources TypeScript et des E2E sans erreur. Pas de validation des templates Angular ou des dépendances.
- Les commandes Maven et Docker ont échoué immédiatement (binaires absents). `npm ci --offline` a échoué (cache manquant et Node incompatible avec certaines dépendances). Les registres ne sont pas résolus. JDK 21 et Node 22.16 disponibles, alors que le projet demande Java 25 et Node 24 compatible.

## Risques et limites
Pas de test intégré, pas de benchmark de charge, pas de scan dépendances, pas de vérification d’interface, pas de recette MySQL, pas de validation ClamAV/EICAR. Le cache est local à une instance et le TTL reste nécessaire pour les modifications externes/les autres instances ; aucun mécanisme distribué n'est revendiqué. Le PDFBox reste dans le processus backend ; l’OCR, la sandbox de parsing, le scan rétroactif des CV et la réparation d’orphelins après crash restent à faire. La négation est une heuristique à portée limitée : les clauses mixtes peuvent entraîner une abstention injustifiée et certains contextes restent non détectés. La similarité lexicale du mode hybrid n'est pas corrigée par cette heuristique. Pas de contrôle de biais validé, pas de modèle neuronal intégré ni entraîné, pas de MFA, pas de copilot génératif. Pas de nouveau ATS complet, de SSR, de traduction intégrale ou de refonte générale. Aucun serveur, domaine, compte ElevenLabs, corpus indépendant ou checkpoint local fourni : aucun déploiement, enregistrement vidéo ni voix naturelle RC2 réalisés. Les rapports 60–80 pages, présentations actualisées et Academy complète ne sont pas livrés. Les anciens médias ne doivent pas être utilisés comme preuve RC2.

## Décision de publication
**NO-GO production**. L’archive est une candidate technique, non une production finale. Exécuter `verify-local.ps1` ou `scripts/validation/verify-full.sh`, compléter les parcours métiers et sécurité en staging et fermer les critères de `DELIVERY_CHECKLIST.md`. Aucun test n’a été désactivé pour obtenir ce statut.
