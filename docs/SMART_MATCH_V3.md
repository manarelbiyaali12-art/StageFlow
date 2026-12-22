# Mise à jour RC2

Le dictionnaire passe de 38 à 68 concepts ; le texte candidat utilise désormais une exclusion conservatrice des clauses négatives ou d'apprentissage. Les résultats RC2 sont dans `AI_EVALUATION_REPORT.md` et `../deliverables/validation/rc2/`. Le contenu ci-dessous décrit la **RC1 historique**.

---

# Smart Match 3.0 — expérimentation multilingue

## Activation et périmètre
Dans `.env`, définir `MATCHING_MODE=concepts`, puis `docker compose up -d --build`. Le mode `hybrid` reste la valeur par défaut (compatibilité et couverture métiers). `rules` désactive le volet textuel. Les scores recruteur et les évaluations historiques administrateur restent à règles v1. Le moteur n'est ni un système de rejet ni un modèle de probabilité d'embauche.

## Méthode
`ConceptMatcher.java` normalise les textes Unicode, les diacritiques et certaines variantes arabes, puis détecte 38 concepts techniques dans un dictionnaire EN/FR/AR. Les vecteurs binaires évitent que la répétition des mots améliore artificiellement le score. Pour deux ensembles P et O, cosinus = |P∩O| / sqrt(|P||O|). Si l'un contient moins de deux concepts, le moteur s'abstient et revient au score v1. Sinon, le score combine les critères métier repondérés (80 points) et le cosinus absolu (20 points). Le résultat est expliqué par la liste des concepts communs, le détail des points et le moteur `concepts-v3`. Les mentions d'un CV ne modifient pas les compétences déclarées ni le score recruteur. Aucun CV n'est envoyé à une API externe. Le dictionnaire n'est ni un modèle neuronal, ni entraîné sur des données de recrutement.

## Évaluation exécutée
Voir `deliverables/validation/v3_benchmark.json`. 30 exemples synthétiques écrits pour diagnostiquer les synonymes, faux positifs, domaines inconnus et négation. 15 positifs, 15 négatifs. 28 cas couverts par V3 (93,3 %). AP 0,834 et AUC 0,903 sur les seuls cas couverts ; TF-IDF lexical de référence sur les mêmes cas : AP 0,794, AUC 0,730. Le seuil de diagnostic 0,60 n'est pas un seuil de recrutement. Les cas C27/C28 sont des faux positifs de négation ; C21/C22 des abstentions. Ce benchmark ne teste pas la version hybrid-v2 complète, ne mesure pas le ranking des offres par étudiant et ne constitue pas une validation indépendante. Ne pas extrapoler ces chiffres à la production.

## Reproduction
Depuis la racine (Linux/macOS/WSL ou Git Bash avec JDK 21+ et Python) :
```sh
bash scripts/validation/run-offline-v3.sh > deliverables/validation/v3_offline_java.txt
python -m pip install -r ai-evaluation/requirements.txt
python ai-evaluation/evaluate.py
```
Pour un vrai corpus, obtenir les consentements, retirer les identifiants, documenter la provenance, grouper par candidat et offre/entreprise, séparer chronologiquement apprentissage/validation/test, éviter les doublons inter-splits, définir les labels avec plusieurs évaluateurs, analyser les biais et mesurer AP, Recall@K et NDCG@K par candidat. Ne pas utiliser les décisions historiques seules comme vérité terrain. Le code Python permet de comparer un checkpoint SentenceTransformer local préinstallé via `--model-dir`, sans téléchargement. Il n'est pas intégré à l'application et n'a pas été exécuté : aucun modèle local disponible. Aucun entraînement, test de surapprentissage ou validation réelle n'est déclaré. Les tests d'équité doivent couvrir des variations contre-factuelles et des sous-groupes autorisés et documentés.
