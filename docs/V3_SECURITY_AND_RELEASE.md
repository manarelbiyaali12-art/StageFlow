# StageFlow 3.0 — sécurité et gate de publication

## CV uploads
Le service `FileStorageService` lit au plus 5 MiB + 1 octet, vérifie la signature PDF, soumet exactement ces octets au scanner ClamAV INSTREAM lorsqu'il est requis, puis écrit uniquement les octets acceptés. `ResumeService` extrait le texte depuis le fichier stocké. Le profil prod active le scan obligatoire ; le service `clamav` de Compose est interne, sans port publié, avec stockage persistant des signatures. Un résultat inconnu, un échec ou une indisponibilité bloque l'upload (503), et une réponse infectée produit une erreur 400. Les signatures doivent être à jour. L'image ClamAV et son digest doivent être validés avant publication ; ne pas exposer le port 3310. Le réseau privé est supposé fiable ; ClamAV INSTREAM ne fournit pas de TLS/authentification. Les délais bornent la connexion et les E/S du socket ; la résolution DNS et les ressources d'exécution doivent être surveillées. Le scan ne garantit pas qu'un PDF est sain, n'inspecte pas rétroactivement les CV existants et ne remplace pas l'isolation du parseur.

## Vérification réelle requise
- Démarrer l'image ClamAV dans un environnement de staging isolé ; vérifier `PING`, signature à jour, PDF propre, fixture antivirus officielle de test et interruption du scanner. Ne pas utiliser de malware réel. Vérifier qu'aucun fichier rejeté n'est persisté et qu'aucune extraction n'a lieu.
- Exécuter les tests Spring, MySQL, Angular, Playwright et les scans de dépendances de la CI existante. Les 19 contrôles isolés vérifient le protocole sur serveur simulé, pas un daemon ClamAV.
- Exécuter les tests E2E avec `MATCHING_MODE=concepts`, en plus du mode par défaut. Examiner les scores, l'abstention, la langue et l'accessibilité.
- Ajouter MFA TOTP/WebAuthn avec enrôlement réauthentifié, recovery codes hachés, anti-replay, challenge limité dans le temps avant émission de JWT, rotation de session et tests. MFA NON implémentée dans cette livraison ; pas de fausse sécurité.
- Définir et mesurer les SLO sur staging, scanner les images, faire une revue indépendante, tester backup/restore et valider la politique de conservation. Pas de déploiement public effectué.

## Statut des anciens livrables
Les captures et vidéos originales sont conservées, uniquement historiques. Aucun enregistrement navigateur V3 ni narration ElevenLabs n'a été produit. Les preuves de validation historiques restent disponibles et ne sont pas des résultats V3. Aucun rapport de 60–80 pages n'est prétendu livré.
