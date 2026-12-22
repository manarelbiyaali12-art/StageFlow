from pathlib import Path
import json, re, textwrap, html, math
from reportlab.pdfgen import canvas
from reportlab.lib.pagesizes import A4
from reportlab.lib import colors
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import Paragraph, Frame
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.enums import TA_LEFT
from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from PIL import Image
R=Path.cwd(); V=R/'deliverables/validation/platinum_rc2'; O=R/'deliverables'; report=json.loads((V/'synthetic_research/evaluation.json').read_text());
# Core report authored for this release; annexes are explicit extracts of source documentation.
sections=[
('01 • Résumé et abstract','Concevoir une plateforme de recrutement de stagiaires explicable',[
'StageFlow traite un problème concret : la dispersion des offres de stage et le manque de visibilité sur les candidatures. Le projet rassemble un espace étudiant, un mini-ATS recruteur et une administration, avec un moteur de recommandation de compétences. Cette version RC2 consolide les correctifs précédents et ajoute des preuves expérimentales reproductibles, sans prétendre à une mise en production.',
'Les travaux réalisés comprennent le renforcement de la configuration TOTP, une rotation opérateur testée, un chargement sécurisé de checkpoints locaux, un corpus synthétique de 576 couples et une campagne de charge locale de 800 requêtes. La validation intégrale Spring/MySQL/Angular reste bloquée. Les résultats démontrent le fonctionnement de composants isolés et une capacité de recherche, non la qualité du recrutement réel.',
'Abstract — StageFlow is a modular web platform for internship discovery and recruitment. This engineering candidate evaluates an explainable matching pipeline, isolated security mechanisms and private NLP service behavior. The synthetic benchmark is not an external validation dataset; no real candidates were processed. The full integration and public deployment gates remain open.',
'Mots-clés : Angular, Spring Boot, MySQL, NLP, OCR, recommandation, TOTP, sécurité, validation expérimentale.'], 'PLATINUM_RC2_STATUS.md'),
('02 • Contexte et objectifs','Du parcours étudiant au recrutement collaboratif',[
'Le cahier des charges identifie quatre catégories d’acteurs : visiteur, étudiant, recruteur et administrateur. Le visiteur explore les offres, l’étudiant gère son profil et ses démarches, le recruteur anime un pipeline d’entreprise et l’administrateur modère. Les interactions doivent conserver une frontière claire entre information publique, données personnelles et notes internes.',
'Le premier objectif est la centralisation. Le second est la traçabilité des transitions de candidature. Le troisième est la compréhension des recommandations : les compétences communes ou manquantes sont des pistes d’apprentissage et non des décisions de sélection. Le quatrième est la réduction des erreurs de gestion par des règles métier vérifiées côté serveur.',
'La qualité se mesure sur les parcours et les invariants, pas uniquement sur le nombre de pages ou de fonctionnalités. La recette doit tester une candidature réelle dans une base fictive, depuis la découverte jusqu’à l’entretien, puis vérifier que les comptes non autorisés ne peuvent accéder à ce dossier.'], 'docs/CAHIER_DES_CHARGES.md'),
('03 • Exigences et périmètre','Priorisation des exigences fonctionnelles et non fonctionnelles',[
'Les exigences fonctionnelles incluent recherche paginée, inscription, vérification d’email, gestion d’offres, candidatures et entretiens, notifications, échanges, analyse de profil et administration. Les exigences non fonctionnelles concernent la disponibilité, les limites de charge, l’accessibilité, les langues et la protection des documents.',
'La priorité de la RC2 est de préserver les invariants : une candidature ne doit pas être dupliquée, un utilisateur ne doit pas consulter les données privées d’un autre compte et une action de recrutement ne doit pas contourner les transitions autorisées. Les autorisations doivent être évaluées sur la ressource métier, pas uniquement sur le rôle global.',
'Les améliorations de présentation et d’indexation ne justifient pas l’exposition d’une application non validée. La production reste conditionnée à une recette intégrée, à une revue de sécurité et à des tests de restauration.'], 'docs/CAHIER_DES_CHARGES.md ; docs/THREAT_MODEL.md'),
('04 • Architecture','Monolithe modulaire, service NLP privé',[
'Le frontend Angular consomme une API REST Spring Boot via un proxy de même origine. Le backend représente l’autorité métier ; MySQL conserve les entités, contraintes et transactions. Le moteur NLP Python est un service facultatif, authentifié et borné. Le stockage des CV, le scanner et le système de messagerie complètent ce schéma.',
'Le monolithe modulaire permet de regrouper les opérations liées à une candidature dans une transaction. Les modules métier exposent des DTO, contrôleurs et services ; les repositories matérialisent les accès à la base. Les notifications et emails sont conçus pour être découplés des actions métier par l’outbox et les événements.',
'Un service séparé pour l’analyse de texte a un intérêt lorsque la charge de calcul, les dépendances Python et les limites de ressources diffèrent du backend. Sa panne ne doit pas ouvrir un accès non autorisé ni modifier silencieusement une décision métier. Les délais, tailles de réponses et autorisations de transport sont donc testés isolément.'], 'docs/architecture/ARCHITECTURE.md ; ai-engine/stageflow_nlp/server.py'),
('05 • Modèle de données','Contraintes, migrations et intégrité',[
'La base est gérée par Flyway. Les migrations existantes V1 à V9 sont conservées ; Hibernate valide le schéma. Ce choix permet de reproduire la structure et de diagnostiquer une incompatibilité de version avant le lancement. Une migration appliquée ne doit pas être réécrite pour réparer une instance en production.',
'Les relations entre utilisateurs, entreprises, profils, offres, candidatures et entretiens structurent les parcours. Les contraintes d’unicité et clés étrangères complètent les contrôles applicatifs. Les tables de sessions, tokens, notifications et journaux d’audit apportent des éléments de sécurité et de traçabilité.',
'Une preuve importante reste à collecter : rejouer les migrations sur une base neuve MySQL 8.4, puis tester une mise à niveau d’une version antérieure, vérifier les contraintes et les comptes de lignes, enfin exécuter les cas de concurrence avec Testcontainers.'], 'backend/src/main/resources/db/migration ; docs/database/DATABASE_SCHEMA.md'),
('06 • Frontend','Expérience, internationalisation et accessibilité',[
'L’interface utilise les composants Angular, les Signals et les flux RxJS. Le système de design SCSS fournit des variables de couleurs et d’espacement, un thème sombre et des composants communs. Les dictionnaires français, anglais et arabe incluent la direction droite-à-gauche pour l’arabe.',
'La RC2 améliore la landing : largeur et espacement adaptatifs, mouvement décoratif fini et conditionné à la préférence de réduction du mouvement, visibilité du focus dans la recherche et boutons mobiles plus flexibles. Les animations restent CSS et n’ajoutent pas de bibliothèque externe.',
'Les trois dictionnaires ont passé la vérification TypeScript isolée. Le rendu Angular et les templates n’ont pas été compilés ici. Il faut examiner le parcours clavier, le contraste, les tailles mobiles et les captures de Playwright avant d’annoncer une refonte visuelle validée.'], 'frontend/src/app/features/public/landing.component.scss ; frontend/src/app/i18n'),
('07 • Backend','REST, transactions et erreurs métier',[
'Le backend Spring Boot répartit les responsabilités entre contrôleurs, services, entités et repositories. Les contrôleurs interprètent la demande HTTP et les DTO validés. Les services contrôlent les droits de propriété, exécutent les opérations métier et délimitent les transactions. Les erreurs suivent une représentation structurée.',
'La fusion Platinum a restauré une transaction en écriture pour l’export de données et un test de confidentialité plus strict. Une transaction en lecture seule aurait été incohérente avec l’écriture du journal d’audit. Le correctif de code ne garantit pas à lui seul le résultat sur MySQL.',
'Le scénario d’intégration exige un export réussi pour le propriétaire, l’absence d’adresse email étrangère dans le résultat, et une ligne d’audit cohérente. Il faut aussi réexécuter les cas historiques d’invitation équipe, de révocation de session et d’email.'], 'backend/src/main/java/dev/stageflow/privacy ; backend/src/test/java'),
('08 • Sécurité','Cookies, sessions et TOTP',[
'Les cookies HttpOnly, le jeton CSRF et les contrôles de session limitent certains risques de vol et de requêtes intersites. Les contrôles de rôle et de propriété doivent être imposés par l’API. Le TOTP existant utilise une vérification de fenêtre et un compteur atomique en base pour limiter la réutilisation d’un code.',
'La production exige le TOTP pour les administrateurs. La RC2 relie explicitement le fichier secret opérateur au conteneur en lecture seule. La rotation opérateur valide la structure, refuse les doublons et permissions publiques, et remplace le fichier de manière atomique. Trois tests de fichiers passent.',
'La récupération ne devient pas pour autant une MFA en libre-service. L’identité doit être vérifiée par procédure indépendante, le service isolé et les conteneurs recréés. La preuve de révocation des anciennes sessions et les Passkeys WebAuthn restent à implémenter ou tester. Aucun contournement du deuxième facteur n’est livré.'], 'MfaPolicy.java ; scripts/validation/rotate-mfa.py ; docker-compose.prod.yml'),
('09 • Données personnelles','Stockage des CV, OCR et minimisation',[
'Les CV peuvent contenir des informations personnelles inutiles au matching. Le système doit limiter la collecte aux compétences et aux données nécessaires au service. Le téléversement PDF doit appliquer des limites de taille, valider le format, scanner le contenu et conserver le document dans un espace privé.',
'L’OCR est utile pour les PDF numérisés sans couche texte. La séparation du processus, les bornes temporelles et la gestion des erreurs réduisent les risques de saturation ou de documents mal formés. Une assertion simulée sur le protocole du scanner ne prouve pas la détection de logiciels malveillants réels.',
'Pour la recette, utiliser des CV fictifs et des cas de fichiers invalides, vérifier que le stockage ne devient jamais public et que les opérations de suppression, d’export et de rétention correspondent aux règles choisies. L’étude expérimentale RC2 n’utilise aucune donnée de candidat réel.'], 'docs/PRIVACY.md ; ai-engine/tests ; backend/src/main/java/dev/stageflow/student'),
('10 • Matching','Règles, similarité et explicabilité',[
'La recommandation rapproche les caractéristiques professionnelles et les exigences des offres. Les règles pondérées ont un intérêt pédagogique : un étudiant peut identifier les compétences attendues et comprendre une partie de son résultat. La similarité textuelle complète ces règles mais n’est pas une mesure de la valeur humaine.',
'Le pipeline de recherche combine TF-IDF de mots et de caractères, similarité conceptuelle et indicateur de disponibilité du score. Les vectoriseurs sont appris exclusivement sur train. L’encodeur multilingue local est optionnel et soumis à une validation de forme, valeurs finies et normalisation des vecteurs.',
'La RC2 fournit un contrôle de poids safetensors et une sonde FR/EN/AR. Les dépendances et poids ne sont pas disponibles dans cet environnement : seuls les tests simulés du contrat de l’encodeur ont été exécutés. Le moteur de production n’est pas remplacé par le modèle expérimental.'], 'ai-evaluation/independent_validation.py ; ai-evaluation/verify_real_encoder.py'),
('11 • Protocole expérimental','Construction du corpus fictif et absence de fuite directe',[
'Le corpus est composé de 96 profils fictifs et 576 couples profil/offre. Chaque partition contient 32 profils, 192 couples et 64 pertinents. Les familles de compétences sont distinctes entre train, validation et test. Les identifiants et les textes sont contrôlés par le chargeur afin de refuser les doublons inter-partitions.',
'Les labels sont définis par les règles de génération : deux offres pertinentes et quatre alternatives par profil, dont une offre comportant un distracteur lexical. Cette construction permet de tester le pipeline et des difficultés de transfert, mais partage un gabarit commun et n’est pas une annotation indépendante.',
'Les modèles trainables comparés sont Dummy, régression logistique et forêt aléatoire. La sélection entre ces modèles est faite sur AP validation ; le holdout est évalué ensuite. Les baselines lexicales et conceptuelles sont calculées séparément. La métrique AP pooled mesure le classement global ; les métriques macro par candidat complètent cette analyse.'], 'ai-evaluation/create_synthetic_corpus.py ; independent_validation.py'),
('12 • Résultats ML','Les baselines restent plus fortes que le modèle entraîné',[
'La régression logistique est le meilleur des trois modèles entraînables selon AP validation (0,56438, contre 0,39750 pour Random Forest et 0,33333 pour Dummy). Sur le holdout, AP = 0,73849, ROC-AUC = 0,90649 et Brier = 0,12862. Le MAP par profil est de 0,98438 sur six offres jugées par profil.',
'La baseline TF-IDF caractères atteint une AP validation de 0,89238 et une AP test de 0,96852. Ce résultat est plus élevé que celui du modèle trainable. L’AP train de la régression atteint 1,0 : un écart de 0,43562 avec validation alerte sur l’adaptation aux données d’apprentissage et le transfert entre familles.',
'Le rechargement du fichier joblib reproduit exactement les métriques du holdout. Cette preuve concerne la reproductibilité logicielle, pas la généralisation. Aucune décision de mise en service ne doit être prise sur ces données. La prochaine expérience doit fixer le protocole sur un corpus externe avec annotations humaines et choisir la baseline ou le modèle avant le holdout.'], 'deliverables/validation/platinum_rc2/synthetic_research/evaluation.json'),
('13 • Vérifications et qualité','136 vérifications hétérogènes réussies hors intégration',[
'La campagne principale comporte 38 tests Python NLP/OCR/HTTP, 15 tests de recherche, 34 assertions Java isolées du matching et scanner simulé, 15 assertions TOTP, 9 de transport et 9 de Career Planning TypeScript. Le total est 120. S’ajoutent 3 tests de rotation de fichier, 12 assertions sitemap et une vérification de rechargement.',
'Ces éléments ne représentent ni 136 tests Maven, ni une couverture globale. Le script de portes de validation a exécuté les composants isolés et enregistré le blocage de Maven/Docker ainsi que l’échec npm hors ligne. La version Node locale n’est pas suffisante pour certaines dépendances verrouillées.',
'La stratégie de recette doit conserver les journaux Maven/Surefire, le rapport JaCoCo, le build Angular, la couverture frontend, les traces Playwright et les logs de Compose. Toute erreur doit conduire à une correction ciblée puis à une nouvelle exécution sur le même commit.'], 'deliverables/validation/platinum_rc2/gates/gates.json'),
('14 • Performance','Charge du service privé : 800 réponses HTTP 200',[
'Le benchmark effectue 80 requêtes à chacun des niveaux de concurrence 1, 2, 4, 8 et 16. Deux scénarios sont évalués : textes répétés avec cache et textes d’offres renouvelés. Chaque requête transporte 50 offres fictives. La charge s’exerce sur un serveur loopback et non sur une application déployée.',
'Les 800 requêtes reçoivent un statut HTTP 200. En cache chaud, les p95 passent de 1,71 ms à un client à 1013,16 ms à 16 clients. Avec textes renouvelés, les p95 passent de 4,01 ms à 1007,74 ms. Le pic de latence à forte concurrence montre que le débit et le temps de réponse ne doivent pas être extrapolés à la production.',
'La recette complète doit mesurer le proxy, le backend, MySQL, l’authentification et les parcours utilisateurs. Les cibles proposées sont p95 inférieur à 500 ms sur la recherche et moins de 1 % d’erreurs, à discuter en fonction de l’infrastructure et des objectifs de service.'], 'deliverables/validation/platinum_rc2/load_warm.json ; load_cold.json'),
('15 • Déploiement et SEO','Infrastructure prête à configurer, non publiée',[
'Le projet dispose d’une configuration de proxy Caddy, de conteneurs et d’un sitemap dynamique conditionné à l’indexation. La RC2 ajoute un contenu HTML de chargement compréhensible avant le bootstrap Angular. Le sitemap pur Java passe douze assertions de construction, échappement et validation d’origine.',
'Le contenu HTML initial n’est pas du SSR Angular. Une future implémentation devra rendre les routes publiques avec données publiques, éviter tout cache personnalisé et vérifier codes HTTP et balises canonical. Il ne faut pas activer l’indexation d’un environnement de démonstration.',
'La publication nécessite un domaine autorisé, DNS, serveur, accès SMTP, clés, secrets MFA, backups testés et revue sécurité. L’envoi du sitemap à Google Search Console exige une propriété vérifiée. Aucun domaine ni compte n’a été fourni et aucun déploiement public n’est effectué.'], 'docs/PLATINUM_RC2_ACCEPTANCE.md ; deploy/Caddyfile'),
('16 • Conclusion et perspectives','Du prototype démontrable à une release vérifiée',[
'Le projet dispose d’une architecture cohérente, de modules métier riches et de mécanismes de sécurité explicites. La RC2 contribue à la qualité par de nouvelles preuves isolées, un protocole expérimental et une meilleure reproductibilité. Elle conserve la distinction entre code écrit, composant testé et service accepté.',
'Les prochains jalons sont ordonnés par risque : environnement de compilation et intégration ; sécurité et récupération ; qualité scientifique du matching ; validation visuelle et performance ; déploiement contrôlé. Le statut NO-GO doit rester tant que les preuves critiques ne sont pas collectées.',
'Les annexes qui suivent reproduisent des extraits de la documentation technique fournie avec le projet. Elles servent de références de conception et d’étude. Certaines décrivent des versions historiques : leurs chiffres ou déclarations de validation ne sont pas des résultats RC2. Les mesures fraîches sont uniquement celles du chapitre de résultats et des journaux RC2.'], 'PLATINUM_RC2_STATUS.md ; docs/PLATINUM_RC2_ACCEPTANCE.md'),
]
# 43 annex pages, distributed by actual source material length, each page is an explicitly labelled extract.
annex_files=['docs/CAHIER_DES_CHARGES.md','docs/architecture/ARCHITECTURE.md','docs/database/DATABASE_SCHEMA.md','docs/uml/UML.md','docs/api/API_DOCUMENTATION.md','docs/THREAT_MODEL.md','docs/PRIVACY.md','docs/TESTING.md','docs/DEPLOYMENT.md','docs/SMART_MATCH_V3.md','docs/NLP_ENGINE.md','docs/INDEPENDENT_CORPUS_PLAN.md','docs/PLATINUM_RC2_ACCEPTANCE.md','docs/LEARNING_GUIDE_CONCEPTS.md']
fontdir=Path('/usr/share/fonts/truetype/dejavu');pdfmetrics.registerFont(TTFont('DV',str(fontdir/'DejaVuSans.ttf')));pdfmetrics.registerFont(TTFont('DV-B',str(fontdir/'DejaVuSans-Bold.ttf')));pdfmetrics.registerFont(TTFont('DV-M',str(fontdir/'DejaVuSansMono.ttf')))
W,H=A4; ink=colors.HexColor('#15243D'); accent=colors.HexColor('#286AA1'); muted=colors.HexColor('#56677E')
output=O/'reports/StageFlow_4.0_Platinum_RC2_Rapport_academique.pdf'; c=canvas.Canvas(str(output),pagesize=A4);c.setTitle('StageFlow 4.0 Platinum RC2 — Rapport académique');c.setAuthor('StageFlow — dossier de projet')
page=0
style=ParagraphStyle('body',fontName='DV',fontSize=11,leading=17,textColor=ink,spaceAfter=12)
small=ParagraphStyle('small',fontName='DV',fontSize=9,leading=13,textColor=muted)

def base(kicker,title):
 global page;page+=1;c.setFillColor(accent);c.rect(0,H-9,W,9,fill=1,stroke=0);c.setFont('DV-B',9);c.setFillColor(accent);c.drawString(46,H-42,'STAGEFLOW  /  PLATINUM RC2');c.setFont('DV',8);c.setFillColor(muted);c.drawRightString(W-46,H-42,'DOSSIER ACADÉMIQUE  •  NO-GO PUBLIC');c.line(46,H-51,W-46,H-51);c.setFont('DV-B',11);c.setFillColor(accent);c.drawString(46,H-78,kicker);y=H-103
 words=title.split(); lines=[]; line=''
 for word in words:
  trial=(line+' '+word).strip()
  if line and pdfmetrics.stringWidth(trial,'DV-B',21)>W-92: lines.append(line); line=word
  else: line=trial
 if line: lines.append(line)
 for line in lines: c.setFont('DV-B',21);c.setFillColor(ink);c.drawString(46,y,line);y-=27
 c.setStrokeColor(colors.HexColor('#D7E0EA'));c.line(46,45,W-46,45);c.setFont('DV',8);c.setFillColor(muted);c.drawString(46,29,'StageFlow 4.0  •  12 décembre 2026  •  Dossier de projet');c.drawRightString(W-46,29,str(page));return y-14

def para(text,y,st=style):
 p=Paragraph(html.escape(text),st);w,h=p.wrap(W-92,700);p.drawOn(c,46,y-h);return y-h-st.spaceAfter
# Cover with simple hierarchy
page+=1;c.setFillColor(ink);c.rect(0,0,W,H,fill=1,stroke=0);c.setFillColor(colors.HexColor('#62D5BD'));c.rect(46,H-120,75,7,fill=1,stroke=0);c.setFont('DV-B',13);c.drawString(46,H-155,'PROJET DE GÉNIE LOGICIEL ET IA');c.setFillColor(colors.white);c.setFont('DV-B',42);c.drawString(46,H-242,'StageFlow 4.0');c.setFont('DV-B',23);c.drawString(46,H-284,'AI Career Intelligence');c.setFont('DV',17);c.drawString(46,H-316,'Platinum RC2 — rapport académique');c.setFont('DV',13);c.drawString(46,H-383,'Conception, implémentation et évaluation expérimentale');c.setFont('DV',12);c.drawString(46,185,'Your talent. Your future. Your flow.');c.drawString(46,157,'12 décembre 2026');c.setFillColor(colors.HexColor('#F3C26A'));c.drawString(46,95,'CANDIDAT À LA RECETTE  /  NON VALIDÉ POUR LA PRODUCTION');c.showPage()
y=base('Sommaire','Organisation du dossier');
for i,(k,t,_,_) in enumerate(sections,3):
 c.setFont('DV',10);c.setFillColor(ink);c.drawString(46,y,k.split(' • ')[1]);c.setFillColor(muted);c.drawRightString(W-46,y,str(i));y-=21
c.setFont('DV-B',10);c.setFillColor(ink);c.drawString(46,y-10,'Annexes : documentation de conception, API, sécurité et guide technique');c.drawRightString(W-46,y-28,'19 et suivantes');c.showPage()
for k,t,ps,src in sections:
 y=base(k,t)
 for p in ps:y=para(p,y)
 y-=8;y=para('Référence dans le dépôt : '+src,y,small)-20
 # Grounded illustrations: archived UI or fresh benchmark; do not imply new browser runs.
 if k.startswith(('06','10')):
  imagefile=R/'docs/screenshots'/('01-landing.png' if k.startswith('06') else '17-smart-match-2-panel.png')
  im=Image.open(imagefile); maxh=min(215,y-100); ratio=min((W-92)/im.width,maxh/im.height)
  if ratio>0:
   c.drawImage(str(imagefile),46+(W-92-im.width*ratio)/2,y-im.height*ratio,width=im.width*ratio,height=im.height*ratio,mask='auto');y-=im.height*ratio+13;para('Figure : capture de démonstration archivée, non issue de RC2.',y,small)
 elif k.startswith('12') and y>250:
  c.setFont('DV-B',10);c.setFillColor(ink);c.drawString(46,y,'Average Precision sur validation — corpus synthétique'); y-=25
  for label,v in [('Dummy',.333333),('Random Forest',.397498),('Logistic',.564378),('Char TF-IDF',.892378)]:
   c.setFont('DV',9);c.setFillColor(ink);c.drawString(46,y,label);c.setFillColor(accent);c.rect(174,y-2,320*v,11,fill=1,stroke=0);c.setFillColor(ink);c.drawString(500,y,f'{v:.3f}');y-=22
 elif k.startswith('14') and y>250:
  c.setFont('DV-B',10);c.setFillColor(ink);c.drawString(46,y,'Latence p95 de toutes les requêtes (ms)');y-=22
  c.setFont('DV-B',9);c.drawString(46,y,'Clients');c.drawString(172,y,'Cache chaud');c.drawString(325,y,'Textes renouvelés');y-=17
  warm=json.loads((V/'load_warm.json').read_text())['scenarios'];cold=json.loads((V/'load_cold.json').read_text())['scenarios']
  for a,b in zip(warm,cold):
   c.setFont('DV',9);c.drawString(46,y,str(a['clients']));c.drawString(172,y,str(a['p95_all_ms']));c.drawString(325,y,str(b['p95_all_ms']));y-=17
 c.showPage()
# paginate annex text by measured wrapped lines; preserve code and data; avoid clipping by splitting fixed width at 88 chars.
# Every appendix page has max 46 body lines at 12.2pt; all source lines included, not fake research.
for idx,f in enumerate(annex_files,1):
 raw=(R/f).read_text(encoding='utf8');lines=[]
 if f.endswith('LEARNING_GUIDE_CONCEPTS.md'):
  # Keep the full request trace and backend fundamentals; the complete guide remains in the ZIP.
  cut=raw.find('\n## 3.')
  if cut<0: cut=raw.find('\n### 3.1')
  if cut>0: raw=raw[:cut]+'\n\n[Fin de l’extrait : le guide intégral est disponible dans docs/LEARNING_GUIDE_CONCEPTS.md.]'
  else: raw=raw[:len(raw)//2]+'\n\n[Fin de l’extrait : guide intégral dans le dépôt.]'
 for l in raw.splitlines():
  # normalize markdown punctuation only; retain meaningful content and code.
  l=l.replace('\t','    ')
  if l.startswith('```'):l='[bloc technique '+l[3:]+']' if l[3:] else '[fin du bloc]'
  if not l.strip(): lines.append(''); continue
  lines.extend(textwrap.wrap(l, width=91, replace_whitespace=False,drop_whitespace=True,break_long_words=True,break_on_hyphens=False) or [''])
 # use 48 lines/page, combine short blank runs; no additional blank pages.
 compact=[]
 for l in lines:
  if not l and (not compact or not compact[-1]):continue
  compact.append(l)
 per=48; total=math.ceil(len(compact)/per)
 for n in range(total):
  y=base(f'Annexe {idx:02d}  •  {n+1}/{total}',Path(f).stem.replace('_',' ').title());
  y=para('Source : '+f+' — référence documentaire ; les résultats historiques ne sont pas des preuves RC2.',y,small)-8
  c.setFont('DV-M',8.0);c.setFillColor(ink)
  for l in compact[n*per:(n+1)*per]:c.drawString(46,y,l);y-=11.6
  c.showPage()
c.save(); print('REPORT',page,output)
# PPTX: 16:9, editorial navy/teal, grounded slides and archived screenshots.
prs=Presentation();prs.slide_width=Inches(13.333);prs.slide_height=Inches(7.5)
NAVY=RGBColor(21,36,61);TEAL=RGBColor(37,157,143);WHITE=RGBColor(255,255,255);LIGHT=RGBColor(230,239,247);GRAY=RGBColor(85,103,126);BLUE=RGBColor(40,106,161)
def tb(sl,x,y,w,h,txt,size=20,bold=False,col=NAVY):
 sh=sl.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h));tf=sh.text_frame;tf.word_wrap=True;tf.margin_left=Pt(0);tf.margin_right=Pt(0);tf.margin_top=Pt(0);p=tf.paragraphs[0];p.text=txt;p.font.name='Aptos';p.font.size=Pt(size);p.font.bold=bold;p.font.color.rgb=col;return sh

def rect(sl,x,y,w,h,col):
 sh=sl.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(x), Inches(y), Inches(w), Inches(h));sh.fill.solid();sh.fill.fore_color.rgb=col;sh.line.fill.background();return sh

def slide(title,tag='INGÉNIERIE',dark=False):
 s=prs.slides.add_slide(prs.slide_layouts[6]);s.background.fill.solid();s.background.fill.fore_color.rgb=NAVY if dark else WHITE;rect(s,0,0,13.333,.11,TEAL);tb(s,.6,.36,12,.35,'STAGEFLOW  /  '+tag,12,True,TEAL);tb(s,.6,.96,12.1,1.05,title,32,True,WHITE if dark else NAVY);tb(s,.6,7.12,11,.23,'PLATINUM RC2  •  12.12.2026  •  NO-GO PUBLIC',10,False,LIGHT if dark else GRAY);tb(s,12,7.12,.75,.25,str(len(prs.slides)),10,False,LIGHT if dark else GRAY);return s

def bullets(s,items,x=.7,y=2.1,w=11.7,step=.86):
 for i,t in enumerate(items):rect(s,x,y+i*step+.13,.1,.32,TEAL);tb(s,x+.25,y+i*step,w-.25,.73,t,20,False)

def shot(s,file,items):
 bullets(s,items,w=5.1,step=1.05);p=R/'docs/screenshots'/file;im=Image.open(p);mw,mh=6.9,4.55;scale=min(mw/im.width,mh/im.height);s.shapes.add_picture(str(p),Inches(6.0+(mw-im.width*scale)/2),Inches(2.02+(mh-im.height*scale)/2),width=Inches(im.width*scale),height=Inches(im.height*scale));tb(s,6.0,6.65,6.9,.3,'Capture de démonstration archivée (non RC2)',11,False,GRAY)
s=slide('StageFlow 4.0', 'AI CAREER INTELLIGENCE',True);tb(s,.65,2.3,12,1,'Platinum RC2',40,True,WHITE);tb(s,.7,3.5,11,1.3,'Your talent. Your future. Your flow.\nPlateforme de gestion des stages et de recrutement explicable.',24,False,LIGHT);tb(s,.7,6.15,12,.5,'Candidat d’ingénierie — recette intégrée non validée',18,True,RGBColor(243,194,106))
s=slide('Problématique et proposition de valeur','PRODUIT');bullets(s,['Offres dispersées, candidatures difficiles à suivre.','Un espace étudiant et un ATS recruteur, reliés par un même parcours.','Recommandations de compétences explicables : décision humaine.','Traçabilité et contrôle d’accès par ressource.'])
s=slide('Un parcours étudiant centralisé','EXPÉRIENCE');shot(s,'03-student-dashboard.png',['Profil et CV','Offres et recommandations','Candidatures, entretiens et notifications'])
s=slide('Un pipeline recruteur collaboratif','EXPÉRIENCE');shot(s,'09-recruiter-pipeline.png',['Gestion des offres','Suivi des candidats et entretiens','Règles et droits côté serveur'])
s=slide('Architecture du système','ARCHITECTURE');
for i,(a,b) in enumerate([('Angular','SPA · FR / EN / AR'),('Spring Boot','API · règles · sécurité'),('MySQL','Flyway · transactions'),('Python privé','NLP · OCR · matching')]):
 x=.7+3.1*i;rect(s,x,2.25,2.85,2.05,LIGHT);tb(s,x+.2,2.55,2.45,.5,a,23,True);tb(s,x+.2,3.25,2.45,.75,b,17,False,GRAY)
tb(s,.75,4.75,11.8,1.15,'Proxy même origine, stockage CV privé, scanner et messagerie. Le backend reste l’autorité métier.',22)
s=slide('Matching : explication avant décision','IA');shot(s,'17-smart-match-2-panel.png',['Compétences et critères professionnels','Similarité textuelle et concepts','Score de pertinence, jamais rejet automatique'])
s=slide('Protocole de recherche reproductible','ML');bullets(s,['576 couples fictifs · 96 profils · trois partitions disjointes.','TF-IDF appris sur train ; modèles sélectionnés sur validation.','Dummy, régression logistique, forêt aléatoire ; baselines lexicales.','Aucun corpus indépendant ni vrai candidat : expérience synthétique.'])
s=slide('Les baselines lexicales surpassent le modèle','RÉSULTATS ML');
for i,(lab,v) in enumerate([('Dummy validation',.333333),('Random Forest validation',.397498),('Logistic validation',.564378),('Char TF-IDF validation',.892378)]):
 y=2.05+i*.82;tb(s,.7,y,4.5,.5,lab,18);rect(s,5.2,y+.07,6.5*v,.35,TEAL if i==3 else BLUE);tb(s,11.8,y,.8,.5,f'{v:.3f}',17,True)
tb(s,.7,5.65,12,1,'AP test logistic : 0,738 ; ROC-AUC : 0,906. Écart AP train/val : 0,436. Le modèle reste un artefact de recherche.',19,True)
s=slide('136 vérifications isolées réussies','QUALITÉ');bullets(s,['120 tests/assertions : NLP, recherche, Java, TOTP, transport, TypeScript.','3 tests de rotation MFA + 12 assertions sitemap + 1 rechargement ML.','Pas de preuve de build Angular ni de tests Maven intégrés.','Journaux, scripts et résultats reproductibles inclus dans le ZIP.'])
s=slide('800 requêtes locales ; saturation à 16 clients','PERFORMANCE');bullets(s,['400 requêtes cache chaud + 400 sur textes renouvelés : HTTP 200.','50 offres fictives par requête ; 1 à 16 clients.','p95 à 16 clients ≈ 1 seconde dans les deux scénarios.','Le test exclut Spring, MySQL et Angular ; charge full stack restante.'])
s=slide('Sécurité : MFA et confidentialité','CYBERSÉCURITÉ');bullets(s,['TOTP opérateur, contrôle de réutilisation du code en base.','Montage du fichier secret en production et rotation atomique privée.','Tests de propriété des ressources et confidentialité à rejouer en intégration.','Passkeys, récupération autonome, scan réel et pentest non validés.'])
s=slide('Interface et référencement','UX / SEO');shot(s,'01-landing.png',['Animations CSS limitées et focus visible','Contenu initial HTML et sitemap dynamique','SSR et audit Lighthouse à finaliser'])
s=slide('Plan de recette avant toute mise en ligne','RELEASE');bullets(s,['JDK 25, Maven, Node compatible, Docker : réexécuter CI et Playwright.','Corpus externe licencié + checkpoint multilingue réel.','Audit de sécurité, charge full stack, Lighthouse et revue UX.','HTTPS, domaine autorisé et Search Console après décision GO.'])
s=slide('Conclusion','SOUTENANCE',True);tb(s,.7,2.3,12,1.3,'Une plateforme ambitieuse.\nUne démarche de validation transparente.',35,True,WHITE);tb(s,.7,4.25,11.8,1.1,'RC2 : composants vérifiés, expérimentation reproductible, recette intégrée encore ouverte.',24,False,LIGHT);tb(s,.7,6.15,12,.5,'Merci — Questions & démonstration locale',20,True,RGBColor(98,213,189))
prs.save(O/'presentations/StageFlow_4.0_Platinum_RC2_Soutenance.pptx');print('SLIDES',len(prs.slides))
