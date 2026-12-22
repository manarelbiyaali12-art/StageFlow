# Accès privé — Manar

Nom affiché : **Manar**. Rôle : ADMIN. L’adresse e-mail et le mot de passe sont choisis au premier lancement. Aucun mot de passe prédéfini ni enregistré dans ce document. Conserver le mot de passe et la clé TOTP dans un gestionnaire privé distinct du projet. Ne jamais les transmettre par chat ni capture.

## Première installation (Windows)
Démarrer Docker Desktop. Arrêter l'ancienne instance depuis son dossier (sans `-v`). Pour la précédente démo : `docker compose -p stageflow-genesis down`.
Dans ce nouveau dossier `STAGEFLOW` :

```powershell
Unblock-File .\START_PRIVATE_WINDOWS.ps1
.\START_WINDOWS.bat -InitializeAdmin -WithTranslation
```

Le mode `-WithTranslation` ajoute un traducteur local optionnel; omettre cette option pour tester d'abord la compilation et l'authentification. Le traducteur doit télécharger ses modèles. Aucune donnée privée n'est envoyée au traducteur.

1. Saisir l'adresse e-mail de Manar, ajouter la clé fournie à une application d'authentification TOTP (SHA-1, 6 chiffres, 30 s), confirmer le code courant. Ne pas partager la clé.
2. Saisir exactement le même e-mail pour le bootstrap, puis choisir et confirmer un mot de passe personnel (16 caractères min, 72 octets UTF-8 max). La saisie est masquée.
3. Ouvrir http://localhost:8081/login, saisir l'e-mail et le mot de passe, puis le code TOTP courant. Chaque code ne peut servir qu'une fois.
4. Les autres utilisateurs s'inscrivent avec leurs propres mots de passe. Le serveur n'autorise pas l'auto-attribution du rôle ADMIN.

## Mise à jour d'une installation privée existante
Arrêter cette instance depuis SON dossier avec `STOP_WINDOWS.bat`. Conserver le volume `stageflow-manar_mysql-data`. Sauvegarder et réutiliser exactement son fichier `.env.private` et son dossier `.secrets` (s'il existe), localement et sans les partager. Extraire la nouvelle archive dans un nouveau dossier et y copier ces seuls fichiers secrets depuis l'ancienne installation privée. Ne pas recopier les secrets de la démo. Puis `Unblock-File .\START_PRIVATE_WINDOWS.ps1` et `.\START_WINDOWS.bat -WithTranslation` (sans `-InitializeAdmin`). Si l'ancien compte privé n'a pas de clé TOTP, le script demandera l'enrôlement : utiliser l'e-mail exact de l'administrateur existant. Si le fichier MFA existe, il n'est jamais écrasé. En cas de perte de la clé, suivre la procédure opérateur `docs/MFA.md` si disponible et contrôler la révocation des anciennes sessions; ne pas désactiver MFA ni supprimer la base. Conserver une sauvegarde chiffrée des secrets.

## Validation locale
```powershell
Unblock-File .\VERIFY_PRIVATE_WINDOWS.ps1
.\VERIFY_PRIVATE_WINDOWS.ps1
# Si Node/npm sont installés :
.\VERIFY_PRIVATE_WINDOWS.ps1 -Browser
```
La recette publique vérifie les 4 langues et les permissions anonymes. Tester ensuite manuellement avec les comptes autorisés : admin (MFA exigée, code incorrect/rejoué refusé, audit), étudiant et recruteur (dashboard, profil, candidatures, offres, entretiens, messages, réglages, mobile, RTL). Utiliser des données de test et ne pas publier de données personnelles. La traduction automatique se vérifie en publiant une offre de test puis en changeant de langue sur ses cartes et sa fiche publique.

Voir `PRIVATE_MULTILINGUAL_STATUS.md`. Ce mode HTTP local ne constitue pas un déploiement public sécurisé. Ne jamais exposer les ports locaux ni Mailpit sur Internet.
