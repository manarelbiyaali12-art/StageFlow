> **Mise à jour :** suivre `README_ADMIN_PRIVATE.md` pour cette édition multilingue et MFA. Les instructions ci-dessous sont historiques.

# StageFlow Genesis — Private Edition | Manar

## Démarrage Windows (première fois)

Cette archive contient tout le projet, pas un patch. Extraire dans un **nouveau dossier** et ouvrir PowerShell à la racine `STAGEFLOW`. Docker Desktop doit être démarré. Arrêter les précédentes instances locales si elles occupent le port 8081 (depuis leur dossier) : `docker compose -p stageflow-genesis down` ou, pour le précédent correctif, sa commande d'arrêt documentée. Ne pas utiliser `down -v` : les anciennes bases et les CV restent conservés.

Dans le nouveau dossier, après vérification du script source :

```powershell
Unblock-File .\START_PRIVATE_WINDOWS.ps1
.\START_WINDOWS.bat -InitializeAdmin
```

Le script demande l'adresse e-mail de l'administratrice Manar, puis un mot de passe personnel de 16 caractères minimum (72 octets UTF-8 maximum), à confirmer. La saisie du mot de passe est masquée. Le helper dans Docker nécessite une connexion Internet pour son image Python et bcrypt. Le script enregistre un hachage BCrypt coût 12 temporaire, initialise le premier compte administrateur et retire la configuration de bootstrap. Il ne change pas le mot de passe d'un administrateur déjà existant.

**Identifiant administrateur :** l'adresse que vous saisissez. **Nom affiché : Manar.** Aucun mot de passe administrateur prédéfini. Conserver le mot de passe dans un gestionnaire de mots de passe personnel, pas dans ce README, un ZIP, Git, une capture ou un fichier texte partagé.

La nouvelle base `stageflow-manar_mysql-data` est isolée des anciennes bases de démonstration. `.env.private` contient les secrets locaux indispensables à la base ; le conserver en privé et le sauvegarder de façon sécurisée. Ne jamais le partager. En cas de volume existant sans configuration correspondante, restaurer la configuration d'origine plutôt que supprimer le volume.

## Démarrages suivants

```powershell
.\START_WINDOWS.bat
```

Application : http://localhost:8081 — messagerie locale de test : http://localhost:8025. L'adresse de connexion est celle choisie lors de l'initialisation. Les étudiants et recruteurs créent leurs comptes avec leurs propres mots de passe. Mailpit reçoit les messages de vérification et de récupération uniquement sur cette machine ; il ne délivre pas de vrais e-mails externes.

Arrêt (sans effacer les données) : ` .\STOP_WINDOWS.bat `.

Diagnostic :

```powershell
docker compose -p stageflow-manar --env-file .env.private -f docker-compose.yml -f docker-compose.private.yml ps
docker compose -p stageflow-manar --env-file .env.private -f docker-compose.yml -f docker-compose.private.yml logs --tail=150 backend
```

Masquer les secrets et données personnelles avant de transmettre des logs.

## Mode privé et traductions

- Les comptes et offres fictifs ne sont pas initialisés dans la base privée. Le bandeau de démonstration reste réservé au véritable mode de test, pour ne pas présenter des données fictives comme réelles. Les anciens tests et données de démonstration restent séparés.
- Aucun bouton d'accès rapide ni mot de passe de démonstration dans la page de connexion. Ligne de copyright du pied de page retirée ; liens légaux conservés.
- Interface FR/EN/AR enrichie, y compris tableaux de bord et fiches entreprises. Le choix AR applique RTL, dates et unités locales. Les noms propres, termes techniques, CV, annonces et descriptions écrites par les utilisateurs restent dans leur langue originale. Les messages dynamiques/API et toutes les vues doivent encore être contrôlés en navigateur ; aucune certification de traduction intégrale n'est revendiquée.
- La base privée utilise des mots de passe individuels hachés BCrypt. Ne pas réutiliser les identifiants de démonstration. Les fixtures et scripts de test historiques ne sont pas des identifiants du mode privé.
- Mode local uniquement : le TLS public, la délivrabilité SMTP réelle, la MFA administrateur obligatoire, le scanner antivirus et l'audit complet doivent être configurés/validés avant exposition sur Internet.

## Validation

Le démarrage de la version précédente a été constaté sur le PC Windows. Cette édition modifiée n'a pas encore été compilée ou exécutée avec Docker. Les rapports historiques restent des preuves des anciennes versions, non de cette édition. Voir `PRIVATE_EDITION_STATUS.md` pour les vérifications réellement effectuées.
