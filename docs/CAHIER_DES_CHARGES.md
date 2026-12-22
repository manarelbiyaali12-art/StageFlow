# Cahier des charges — StageFlow

> **Sujet :** Conception et développement d'une plateforme web de gestion des offres de stage et de suivi des candidatures.
> **Slogan :** *Your talent. Your future. Your flow.*

## 1. Contexte

Au Maroc comme ailleurs, la recherche de stage (PFE, PFA, stage d'initiation, stage d'été) se fait aujourd'hui de façon éparpillée :
offres publiées sur LinkedIn, dans des groupes WhatsApp, par e-mail ou sur les sites des écoles. Les entreprises,
surtout les PME, reçoivent les CV par e-mail et les trient dans des tableurs.

## 2. Problématique

**Comment centraliser, structurer et rendre transparent le processus de recrutement des stagiaires, pour les étudiants comme pour les entreprises ?**

| Acteur | Douleur actuelle |
|---|---|
| Étudiant | Ne sait pas où en sont ses 30 candidatures ; ne comprend pas pourquoi une offre lui correspond (ou pas) ; reçoit rarement une réponse. |
| Recruteur | CV non structurés, pas d'historique, pas de pipeline partagé entre collègues, aucun indicateur. |
| École / plateforme | Aucune modération : offres trompeuses, données personnelles mal protégées. |

## 3. Objectifs

1. Centraliser offres, profils, candidatures, entretiens et échanges dans **une seule plateforme**.
2. Rendre chaque candidature **traçable** (historique daté de chaque changement de statut).
3. Proposer un **score de compatibilité explicable** (Smart Match) — aide à la décision, jamais décision automatique.
4. Offrir aux entreprises un **mini-ATS** (pipeline Kanban, entretiens, notes internes, statistiques).
5. Garantir **sécurité et protection des données** dès la conception.

## 4. Étude de l'existant (synthèse)

| Solution | Points forts | Limites pour notre cas |
|---|---|---|
| LinkedIn Jobs | Audience énorme | Pas centré stage/PFE, pas de suivi détaillé côté étudiant, matching opaque |
| Welcome to the Jungle | Pages entreprise soignées | Peu présent sur le marché marocain des stages, pas d'analyse de compétences |
| Plateformes d'écoles | Proches des étudiants | Souvent de simples listes d'offres, pas de pipeline recruteur |
| E-mail + Excel | Gratuit | Aucune traçabilité, erreurs, pas de statistiques |

**Positionnement de StageFlow :** spécialisé stages, transparent (score expliqué), suivi bout en bout, et moderne.

## 5. Personas

- **Amina, 23 ans, étudiante ingénieure (Bac+5)** — cherche un PFE Full Stack à Rabat/Casablanca. Veut savoir où en sont ses candidatures et quelles compétences travailler.
- **Mehdi, 21 ans, Bac+3 développement web** — cherche un PFA en remote. Profil encore léger : a besoin de recommandations et d'idées de projets.
- **Sofia, Engineering Manager chez une fintech** — publie 3 à 5 offres par an, veut un pipeline clair partagé avec son équipe, et réduire son délai de réponse.
- **Nadia, administratrice de la plateforme** — vérifie les entreprises, modère les offres signalées, suspend les comptes abusifs.

## 6. Acteurs

| Acteur | Description |
|---|---|
| Visiteur | Non authentifié : consulte la landing, les offres publiques et les pages entreprises. |
| Étudiant | Gère son profil/CV, cherche, sauvegarde, postule, suit ses candidatures et entretiens, échange avec les recruteurs. |
| Recruteur | Membre d'une entreprise (plusieurs recruteurs possibles) : gère le profil entreprise, les offres, le pipeline, les entretiens. |
| Administrateur | Modère la plateforme (comptes, entreprises, offres, signalements, catalogue), consulte l'audit. **Ne prend aucune décision de recrutement.** |

## 7. Besoins fonctionnels

### Visiteur
- BF-V1 Consulter la landing (statistiques réelles, offres récentes, entreprises).
- BF-V2 Rechercher et filtrer les offres publiées (texte, ville, domaine, compétence, mode, type, niveau, durée, date, rémunération) avec pagination serveur.
- BF-V3 Consulter le détail d'une offre et la page publique d'une entreprise.
- BF-V4 Créer un compte étudiant ou recruteur ; se connecter.

### Étudiant
- BF-E1 Onboarding guidé en étapes avec sauvegarde progressive.
- BF-E2 Gérer son profil de carrière (formation, niveau, domaine, compétences avec niveau 1–5, préférences, disponibilité, liens, visibilité).
- BF-E3 Gérer jusqu'à 5 CV PDF (upload, téléchargement, suppression).
- BF-E4 Voir son score Smart Match et son explication pour chaque offre.
- BF-E5 Postuler (vérification profil → choix du CV → lettre → récapitulatif).
- BF-E6 Suivre ses candidatures (vues Liste, Tableau, Kanban, Timeline) et retirer une candidature.
- BF-E7 Gérer ses entretiens (calendrier, confirmation, demande de replanification).
- BF-E8 Sauvegarder des offres et être alerté avant leur expiration.
- BF-E9 Consulter Career Insights (Career DNA, compétences demandées/manquantes, idées de projets).
- BF-E10 Échanger avec les recruteurs (messagerie liée à une candidature).
- BF-E11 Recevoir des notifications.

### Recruteur
- BF-R1 Gérer le profil public de l'entreprise.
- BF-R2 Créer une offre en plusieurs étapes, la prévisualiser, l'enregistrer en brouillon, la publier, la modifier, la dupliquer, la suspendre, la clôturer, l'archiver.
- BF-R3 Gérer les candidats dans un pipeline Kanban (drag & drop) avec confirmations pour les décisions.
- BF-R4 Consulter le profil candidat, le CV transmis, le score expliqué, l'historique ; ajouter des notes internes.
- BF-R5 Planifier, modifier, annuler et clôturer des entretiens.
- BF-R6 Consulter le tableau de bord (funnel, délai de première réponse, performance des offres).

### Administrateur
- BF-A1 Tableau de bord global (utilisateurs, entreprises, offres, candidatures, croissance).
- BF-A2 Rechercher/suspendre/réactiver des comptes.
- BF-A3 Vérifier des entreprises.
- BF-A4 Modérer les offres (suspendre/archiver avec motif) et traiter les signalements.
- BF-A5 Gérer le catalogue (compétences, catégories).
- BF-A6 Consulter le journal d'audit.

## 8. Besoins non fonctionnels

| Catégorie | Exigence |
|---|---|
| Sécurité | Mots de passe BCrypt ; JWT courts dans cookies HttpOnly ; refresh tokens rotatifs avec détection de réutilisation ; CSRF (double-submit) ; contrôle d'accès par rôle ET par ressource côté backend ; validation des entrées ; fichiers vérifiés (taille + signature PDF) et stockés hors dossier public ; limitation des tentatives de connexion. |
| Confidentialité | Aucun critère sensible dans le matching ; notes internes invisibles aux étudiants ; l'admin ne lit pas les messages privés. |
| Performance | Pagination et filtres côté serveur ; index SQL ; chargement paresseux des routes Angular ; `default_batch_fetch_size` et `@EntityGraph` contre le N+1. |
| Accessibilité | Cibles WCAG 2.2 AA : contraste, navigation clavier, libellés ARIA, statut jamais transmis par la couleur seule, `prefers-reduced-motion`. |
| Ergonomie | Responsive, dark mode, skeletons, états vides, toasts, Command Palette (Ctrl+K). |
| Maintenabilité | Monolithe modulaire par fonctionnalité ; DTO ; migrations Flyway ; tests automatisés ; CI GitHub Actions. |
| Portabilité | Docker Compose (MySQL + API + Nginx). |

## 9. Règles de gestion

| Code | Règle |
|---|---|
| BR-USR-01 | L'e-mail est unique. Le rôle ADMIN ne peut jamais être choisi à l'inscription. |
| BR-USR-02 | Un compte suspendu ne peut plus se connecter ni appeler l'API ; ses sessions sont révoquées. |
| BR-CMP-01 | Un recruteur appartient à une seule entreprise ; une entreprise peut avoir plusieurs recruteurs. |
| BR-OFF-01 | Cycle de vie : DRAFT→PUBLISHED/ARCHIVED ; PUBLISHED→PAUSED/CLOSED ; PAUSED→PUBLISHED/CLOSED ; CLOSED→ARCHIVED ; EXPIRED→PUBLISHED/ARCHIVED ; ARCHIVED final. |
| BR-OFF-02 | Une offre ne peut être publiée qu'avec une date limite ≥ aujourd'hui. Passé la date limite, une tâche planifiée la passe en EXPIRED. |
| BR-OFF-03 | Seules les offres PUBLISHED non expirées acceptent des candidatures et sont visibles publiquement (DRAFT/ARCHIVED → 404). |
| BR-OFF-04 | Un recruteur ne voit/modifie que les offres de son entreprise (sinon 404). |
| BR-APP-01 | Un étudiant postule au plus une fois par offre (contrôle service + contrainte UNIQUE). |
| BR-APP-02 | Cycle de vie candidature : voir le diagramme d'états. ACCEPTED, REJECTED, WITHDRAWN sont finaux. |
| BR-APP-03 | L'étudiant peut seulement retirer sa candidature ; le recruteur ne peut ni retirer ni « sauter » vers ACCEPTED depuis SUBMITTED ; INTERVIEW_SCHEDULED n'est atteint qu'en planifiant un entretien. |
| BR-APP-04 | Le CV envoyé est copié (instantané) : les modifications ultérieures du CV ne changent pas la candidature. |
| BR-APP-05 | Chaque changement de statut crée une ligne d'historique et une notification à l'étudiant. |
| BR-INT-01 | Un entretien ne peut être planifié que pour un candidat SHORTLISTED (ou déjà en entretien). En ligne ⇒ lien https ; sur site ⇒ adresse. |
| BR-INT-02 | Si le dernier entretien actif est annulé, la candidature revient à SHORTLISTED. |
| BR-MSG-01 | Une conversation est rattachée à une candidature : seuls le candidat et les recruteurs de l'entreprise de l'offre y ont accès. |
| BR-MAT-01 | Le score est calculé avec des poids publics (compétences 55, domaine 10, niveau 10, localisation 10, type 10, disponibilité 5) et ne rejette jamais automatiquement. |
| BR-FIL-01 | CV : PDF uniquement (signature `%PDF-` vérifiée), 5 Mo max, 5 CV max par étudiant. |

## 10. Périmètre MVP et versions

Voir [BACKLOG.md](BACKLOG.md) pour la priorisation détaillée (V1 Professional MVP, V2 Premium, V3 Advanced) et l'état réel de chaque story.
