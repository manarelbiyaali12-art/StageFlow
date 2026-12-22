# StageFlow 4.0 Platinum RC2 — NO-GO production

Base : Platinum Engineering Candidate. Ajouts : corpus fictif et modèle de recherche entraîné, contrôle de rechargement, sonde d'encodeur local safetensors, benchmark chaud/froid, rotation opérateur TOTP, montage MFA production, amélioration CSS landing et contenu HTML de chargement, documentation et nouveaux livrables. Pas d'authentification Passkeys, pas de SSR complet, pas de production publique.

## Résultats frais
- 120 vérifications isolées (38 Python, 15 recherche, 34 Java matcher/scanner simulé, 15 TOTP, 9 transport, 9 TypeScript); traductions type-checkées.
- 3 tests supplémentaires de rotation MFA, 12 assertions Java sitemap, 1 vérification de rechargement du modèle. Ces tests sont indépendants de Spring/MySQL. Total 136 tests/assertions hétérogènes hors recette intégrée.
- 576 couples synthétiques, 192 holdout; AP test logistic 0,73849, ROC-AUC 0,90649. AP validation 0,56438, AP train 1,0; écart important. Char TF-IDF validation AP 0,89238 et test 0,96852 : baseline plus forte. Le modèle n'est pas activé dans le moteur de production.
- 800 requêtes HTTP loopback, 400 cache chaud et 400 textes uniques : 800/800 HTTP 200, p95 à 16 clients ~1 s. Pas de charge full stack.
- `npm ci --offline` : FAIL ENOTCACHED (et version Node insuffisante pour certains paquets). Maven, Docker, JDK 25 et vrais poids absents; pas de compilation complète, Playwright, Lighthouse ni audit de dépendances exécuté.

Lire `docs/PLATINUM_RC2_ACCEPTANCE.md` pour reproduire et poursuivre. Les captures anciennes et documents antérieurs sont historiques. Ne pas présenter les résultats comme validation réelle de recrutement ni comme produit public prêt.

## Nouveaux livrables
- Rapport PDF 75 pages (16 chapitres actuels, couverture/sommaire et annexes techniques en partie historiques clairement signalées). Adapter le nom, l'établissement et les exigences du jury avant remise.
- PowerPoint 14 diapositives et PDF de présentation.
- Deux nouvelles vidéos FR (37 s) et EN vertical (38 s), 30 fps avec voix eSpeak féminine synthétique et SRT. Captures archivées explicitement indiquées ; ni voix naturelle ni capture de la RC2.
