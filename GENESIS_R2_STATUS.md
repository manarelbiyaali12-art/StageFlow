# StageFlow Genesis R2 — NO-GO production

## Base et portée
Suite directe de Genesis validation partielle. Aucun changement de stack ou de migrations historiques. L'archive Unified Final Candidate reste absente. Aucune nouvelle vidéo demandée : les deux MP3, le M4A et le MP4 ElevenLabs existants (voix Antoine) sont conservés octet pour octet, vérification SHA-256 dans `deliverables/validation/genesis-r2/elevenlabs-integrity.json`. La vidéo représente la version historique, pas une capture de R2.

## Nouveaux travaux
- Skill Universe / jumeau numérique initial : projection des compétences déclarées et des liens explicites vers les offres publiques chargées, recherche, sélection, détail de la relation obligatoire/facultative et navigation vers l'offre. Aucun enrichissement ESCO, preuve de certification ou extraction CV supplémentaire. 12 assertions TypeScript isolées réussies. Affichage Angular non compilé/non testé.
- Nouveau contrôle des quasi-doublons entre partitions : Jaccard exact sur ensembles de 5-grammes de caractères des fenêtres normalisées. Seuil 0,85 choisi comme heuristique de revue, pas comme seuil statistiquement validé. Cinq tests réussis. Sur les 576 couples synthétiques historiques, 8 paires d'offres train/test dépassent le seuil (0,863–0,892), donc le gate échoue. Les scores historiques ne sont pas une preuve de généralisation. Pas de retouche du holdout ni de promotion de modèle. Le gate central inclut maintenant ce contrôle et celui du graphe.
- Export de données personnelles : conversion explicite de LocalDate et java.sql.Date en ISO date. Correctif défensif non compilé avec Maven, ne prouve pas la correction du HTTP 500 historique.
- Note académique d'avancement et présentation révisée : nouveaux livrables distincts des documents historiques, sans fausses captures ni fausses validations. La note ne remplace pas le rapport intégral 60–80 pages.

## Blocages non levés
Maven et Docker indisponibles ; Java 21, Node 22 (versions déclarées Java 25, Node 24) ; résolution réseau Maven/npm en échec. Les régressions historiques Maven restent non validées. Pas de compilation Angular, de Playwright, de MySQL/Flyway/ClamAV réels, de corpus indépendant, de poids neuronaux, de LLM/RAG, de MFA autonome/Passkeys, d'espagnol global, de refonte 3D complète, de Lighthouse, de charge full stack, de SSR ni de déploiement public. Le jumeau numérique est partiel, non validé dans un navigateur. Les rapports/vidéos historiques sont préservés.

## Reproduction
`bash scripts/validation/test-skill-universe.sh`
`cd ai-evaluation && python -m unittest test_near_duplicate_audit -v`
`python ai-evaluation/near_duplicate_audit.py --dataset ai-evaluation/platinum_synthetic_corpus.csv --output /chemin/nouveau-rapport.json` (depuis la racine ; code 1 attendu sur le corpus actuel)
`python scripts/validation/genesis-gates.py --full --online --output /chemin/nouveau-dossier` sur machine autorisée équipée des outils. Ne pas utiliser de vrais CV avant recette complète.
